package com.example.relicv2;

import com.example.relicv2.dto.BidDto;
import com.example.relicv2.enums.Role;
import com.example.relicv2.exception.BiddingUnauthorizedException;
import com.example.relicv2.exception.CustomException;
import com.example.relicv2.model.Bid;
import com.example.relicv2.model.Order;
import com.example.relicv2.model.Product;
import com.example.relicv2.model.User;
import com.example.relicv2.repository.BiddingRepository;
import com.example.relicv2.repository.NotificationRepository;
import com.example.relicv2.repository.OrderRepository;
import com.example.relicv2.repository.ProductRepository;
import com.example.relicv2.repository.UserRepository;
import com.example.relicv2.service.BiddingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestDatabase.class)
class BiddingTest {

    private static final long MINIMUM = 1_000L;

    @Autowired BiddingService biddingService;
    @Autowired UserRepository users;
    @Autowired ProductRepository products;
    @Autowired BiddingRepository bids;
    @Autowired OrderRepository orders;
    @Autowired NotificationRepository notifications;
    @Autowired TransactionTemplate transaction;

    private User vendor;
    private User ada;
    private User ben;
    private Product product;

    @BeforeEach
    void setUp() {
        vendor = saveUser(Role.SELLER);
        ada = saveUser(Role.BUYER);
        ben = saveUser(Role.BUYER);
        product = saveOpenProduct();
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void firstBidMayEqualTheMinimum() {
        bid(ada, MINIMUM);

        assertThat(currentBid()).isEqualTo(MINIMUM);
    }

    @Test
    void bidBelowTheMinimumIsRejected() {
        assertRejected(ada, MINIMUM - 1, "minimum bid");
    }

    @Test
    void higherBidTakesTheLeadAndTheOtherBidderIsTold() {
        bid(ada, 1_500);
        bid(ben, 2_000);

        assertThat(currentBid()).isEqualTo(2_000);
        assertThat(leadingBids()).extracting(Bid::getBidAmount).containsExactly(2_000L);
        assertThat(messagesTo(ada)).contains("You have been outbid on " + product.getName());
    }

    @Test
    void bidMustBeatTheCurrentOne() {
        bid(ada, 1_500);

        assertRejected(ben, 1_500, "greater than");
        assertRejected(ben, 1_400, "greater than");
        assertThat(currentBid()).isEqualTo(1_500);
    }

    @Test
    void bidWithoutAnAmountIsRejected() {
        signIn(ada);

        assertThatThrownBy(() -> biddingService.placeBid(product.getId(), new BidDto(null)))
                .isInstanceOf(CustomException.class);
    }

    @Test
    void vendorCannotBidOnTheirOwnItem() {
        signIn(vendor);

        assertThatThrownBy(() -> biddingService.placeBid(product.getId(), new BidDto(2_000L)))
                .isInstanceOf(BiddingUnauthorizedException.class);
    }

    @Test
    void adminsBlockedAndUnverifiedUsersCannotBid() {
        User blocked = saveUser(Role.BUYER);
        blocked.setBlocked(true);
        users.save(blocked);
        User unverified = saveUser(Role.BUYER);
        unverified.setVerified(false);
        users.save(unverified);

        assertRejected(saveUser(Role.ADMIN), 2_000, "Admin users cannot place bids");
        assertRejected(blocked, 2_000, "blocked");
        assertRejected(unverified, 2_000, "verify your email");
    }

    @Test
    void closedAuctionTakesNoBids() {
        product.setBiddingClosed(true);
        products.save(product);

        assertRejected(ada, 2_000, "closed");
    }

    @Test
    void auctionBlockedByAnAdminTakesNoBids() {
        product.setBlocked(true);
        products.save(product);

        assertRejected(ada, 2_000, "not available");
    }

    @Test
    void bidsPlacedAtTheSameTimeLeaveTheHighestInTheLead() throws Exception {
        int count = 8;
        ExecutorService pool = Executors.newFixedThreadPool(count);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> attempts = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            User bidder = saveUser(Role.BUYER);
            long amount = MINIMUM + i * 100L;
            attempts.add(pool.submit(() -> {
                start.await();
                try {
                    bid(bidder, amount);
                } catch (CustomException outbidWhileWaiting) {
                    // Expected when a higher bid got in first.
                }
                return null;
            }));
        }
        start.countDown();
        for (Future<?> attempt : attempts) {
            attempt.get();
        }
        pool.shutdown();

        assertThat(currentBid()).isEqualTo(MINIMUM + count * 100L);
        assertThat(leadingBids()).extracting(Bid::getBidAmount).containsExactly(MINIMUM + count * 100L);
    }

    @Test
    void declaringTheWinnerClosesTheAuctionAndCreatesTheirOrder() {
        bid(ada, 1_500);
        bid(ben, 2_000);
        signIn(vendor);

        biddingService.declareWinner(product.getId());

        assertThat(products.findById(product.getId()).orElseThrow().isBiddingClosed()).isTrue();
        assertThat(ordersForProduct()).singleElement().satisfies(order -> {
            assertThat(order.getCustomer().getId()).isEqualTo(ben.getId());
            assertThat(order.getVendor().getId()).isEqualTo(vendor.getId());
            assertThat(order.getTotalPrice()).isEqualTo(2_000);
            assertThat(order.getCompanyCommission()).isEqualTo(60.0);
        });
        assertThat(messagesTo(ada)).anyMatch(message -> message.startsWith("You lost the bid"));
    }

    @Test
    void winnerCanOnlyBeDeclaredOnce() {
        bid(ada, 1_500);
        signIn(vendor);
        biddingService.declareWinner(product.getId());

        assertThatThrownBy(() -> biddingService.declareWinner(product.getId()))
                .isInstanceOf(CustomException.class);
        assertThat(ordersForProduct()).hasSize(1);
    }

    @Test
    void auctionWithNoBidsHasNoWinner() {
        signIn(vendor);

        assertThatThrownBy(() -> biddingService.declareWinner(product.getId()))
                .isInstanceOf(CustomException.class);
    }

    @Test
    void onlyTheVendorCanCloseReopenOrDeclareTheWinner() throws Exception {
        bid(ada, 1_500);

        signIn(ben);
        assertThatThrownBy(() -> biddingService.closeBidding(product.getId()))
                .isInstanceOf(BiddingUnauthorizedException.class);
        assertThatThrownBy(() -> biddingService.declareWinner(product.getId()))
                .isInstanceOf(BiddingUnauthorizedException.class);

        signIn(vendor);
        biddingService.closeBidding(product.getId());

        signIn(ben);
        assertThatThrownBy(() -> biddingService.reopenBidding(product.getId()))
                .isInstanceOf(BiddingUnauthorizedException.class);

        signIn(vendor);
        biddingService.reopenBidding(product.getId());
        assertThat(products.findById(product.getId()).orElseThrow().isBiddingClosed()).isFalse();
    }

    private void bid(User bidder, long amount) {
        signIn(bidder);
        biddingService.placeBid(product.getId(), new BidDto(amount));
    }

    private void assertRejected(User bidder, long amount, String reason) {
        assertThatThrownBy(() -> bid(bidder, amount))
                .isInstanceOf(CustomException.class)
                .hasMessageContaining(reason);
    }

    private void signIn(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(user.getUsername(), null, "ROLE_" + user.getRole().name()));
    }

    private Long currentBid() {
        return products.findById(product.getId()).orElseThrow().getCurrentBid();
    }

    private List<Bid> leadingBids() {
        return bids.findBidsByProductIdOrderByBidAmountDesc(product.getId()).stream()
                .filter(Bid::getIsWinningBid)
                .toList();
    }

    private List<Order> ordersForProduct() {
        return orders.findAll().stream()
                .filter(order -> order.getProduct().getId().equals(product.getId()))
                .toList();
    }

    private List<String> messagesTo(User user) {
        return transaction.execute(status -> notifications.findByUser(user).stream()
                .map(notification -> notification.getMessage())
                .toList());
    }

    private User saveUser(Role role) {
        String name = role.name().toLowerCase() + "-" + UUID.randomUUID();
        User user = new User();
        user.setFirstname("Test");
        user.setLastname("User");
        user.setUsername(name);
        user.setEmail(name + "@relic.test");
        user.setShopname(role == Role.SELLER ? "Shop " + name : null);
        user.setRole(role);
        user.setVerified(true);
        user.setBlocked(false);
        return users.save(user);
    }

    private Product saveOpenProduct() {
        Product item = new Product();
        item.setName("Vase " + UUID.randomUUID());
        item.setVendor(vendor);
        item.setMinimumBid(MINIMUM);
        item.setCurrentBid(MINIMUM);
        item.setBiddingTimeLimit("2999-01-01 00:00:00");
        item.setBiddingClosed(false);
        item.setBlocked(false);
        return products.save(item);
    }
}
