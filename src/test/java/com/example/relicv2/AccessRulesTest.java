package com.example.relicv2;

import com.example.relicv2.enums.Role;
import com.example.relicv2.model.Order;
import com.example.relicv2.model.Product;
import com.example.relicv2.model.User;
import com.example.relicv2.repository.OrderRepository;
import com.example.relicv2.repository.ProductRepository;
import com.example.relicv2.repository.UserRepository;
import com.example.relicv2.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Every route is listed here with who may call it. A new route fails the first test until it is added. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestDatabase.class)
class AccessRulesTest {

    private static final Set<String> PUBLIC = Set.of(
            "POST /api/v1/auth/register/customer",
            "POST /api/v1/auth/register/vendor",
            "POST /api/v1/auth/login",
            "POST /api/v1/auth/verify-email",
            "POST /api/v1/auth/resend-otp",
            "GET /api/v1/auctions/all",
            "GET /api/v1/auctions/{id}",
            "GET /api/v1/categories",
            "GET /api/v1/categories/top-five-active",
            "GET /api/v1/bid/list/{productId}",
            "GET /api/v1/bid/winning-bid/{productId}",
            "GET /api/v1/reviews/all",
            "GET /api/v1/reviews/product",
            "GET /api/v1/reviews/product/{productId}",
            "GET /api/v1/reviews/application");

    private static final Set<String> SIGNED_IN = Set.of(
            "GET /api/v1/auth",
            "PATCH /api/v1/auth/update",
            "POST /api/v1/auctions",
            "DELETE /api/v1/auctions/{id}",
            "GET /api/v1/auctions/user",
            "GET /api/v1/admin/analytics/user-orders",
            "GET /api/v1/admin/analytics/user-top-selling-products",
            "POST /api/v1/bid/place/{productId}",
            "PATCH /api/v1/bid/close/{productId}",
            "PATCH /api/v1/bid/reopen/{productId}",
            "PATCH /api/v1/bid/declarewinner/{productId}",
            "GET /api/v1/bid/user",
            "GET /api/v1/notifications",
            "GET /api/v1/notifications/unread",
            "PATCH /api/v1/notifications/mark-as-read/{notificationId}",
            "PATCH /api/v1/notifications/mark-all-as-read",
            "DELETE /api/v1/notifications/delete/{notificationId}",
            "DELETE /api/v1/notifications/delete-all",
            "GET /api/v1/orders/user",
            "GET /api/v1/orders/{id}",
            "PUT /api/v1/orders/cancel",
            "PUT /api/v1/orders/mark-shipped/{orderId}",
            "PUT /api/v1/orders/mark-delivered/{orderId}",
            "POST /api/v1/transactions/payment",
            "GET /api/v1/transactions/{id}",
            "POST /api/v1/reviews/product/{productId}",
            "POST /api/v1/reviews/application",
            "POST /api/v1/shippingaddress",
            "GET /api/v1/shippingaddress",
            "POST /api/v1/shop_details",
            "GET /api/v1/shop_details");

    private static final Set<String> SELLER = Set.of("GET /api/v1/auctions/totals");

    /** The user the record belongs to, or an admin. */
    private static final Set<String> OWNER = Set.of(
            "GET /api/v1/shippingaddress/{userId}",
            "GET /api/v1/transactions/user/{userId}",
            "GET /api/v1/suspensions/user/{userId}");

    private static final Set<String> ADMIN = Set.of(
            "GET /api/v1/admin/totals",
            "GET /api/v1/admin/users",
            "PUT /api/v1/admin/users/{userId}/block",
            "PUT /api/v1/admin/users/{userId}/unblock",
            "PUT /api/v1/admin/users/{userId}/make-admin",
            "POST /api/v1/admin/users/suspend",
            "DELETE /api/v1/admin/users/{userId}",
            "GET /api/v1/admin/analytics/users",
            "GET /api/v1/admin/analytics/orders",
            "GET /api/v1/admin/analytics/revenue",
            "GET /api/v1/admin/analytics/top-selling-products",
            "GET /api/v1/admin/analytics/bidding-activity",
            "GET /api/v1/admin/analytics/average-transaction-amount",
            "GET /api/v1/admin/analytics/revenue-by-category",
            "GET /api/v1/audit/all",
            "GET /api/v1/auctions/admin/all",
            "POST /api/v1/auctions/username/create",
            "PUT /api/v1/auctions/{id}/block",
            "PUT /api/v1/auctions/{id}/unblock",
            "PUT /api/v1/auctions/{id}/end",
            "PUT /api/v1/auctions/{id}/reopen",
            "PUT /api/v1/auctions/{id}/reset-winner",
            "PUT /api/v1/auctions/{id}/trophy",
            "GET /api/v1/bid/admin/all-bids",
            "POST /api/v1/categories",
            "PATCH /api/v1/categories/{id}",
            "DELETE /api/v1/categories/{id}",
            "GET /api/v1/categories/admin/all",
            "POST /api/v1/notifications/send",
            "POST /api/v1/notifications/send-admin",
            "GET /api/v1/notifications/admin",
            "POST /api/v1/orders",
            "GET /api/v1/orders/all",
            "GET /api/v1/orders/total",
            "PUT /api/v1/orders/mark-payment-received/{orderId}",
            "PUT /api/v1/orders/mark-vendor-payment-sent/{orderId}",
            "GET /api/v1/suspensions/all",
            "POST /api/v1/transactions/disbursement",
            "GET /api/v1/transactions/all",
            "DELETE /api/v1/transactions/{id}");

    @Autowired MockMvc mvc;
    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping routes;
    @Autowired UserRepository users;
    @Autowired ProductRepository products;
    @Autowired OrderRepository orders;

    // The rules are what is being tested, so nothing behind them runs.
    @MockBean AdminService adminService;
    @MockBean AnalyticsService analyticsService;
    @MockBean AuditTrialService auditTrialService;
    @MockBean AuthService authService;
    @MockBean BiddingService biddingService;
    @MockBean CategoryService categoryService;
    @MockBean NotificationService notificationService;
    @MockBean OrderService orderService;
    @MockBean ProductService productService;
    @MockBean ReviewService reviewService;
    @MockBean ShippingAddressService shippingAddressService;
    @MockBean ShopDetailsService shopDetailsService;
    @MockBean SuspensionService suspensionService;
    @MockBean TransactionService transactionService;

    private User buyer;
    private User seller;

    @BeforeEach
    void setUp() {
        buyer = saveUser(Role.BUYER);
        seller = saveUser(Role.SELLER);
    }

    static Stream<String> publicRoutes() { return PUBLIC.stream().sorted(); }
    static Stream<String> signedInRoutes() { return SIGNED_IN.stream().sorted(); }
    static Stream<String> ownerRoutes() { return OWNER.stream().sorted(); }
    static Stream<String> adminRoutes() { return ADMIN.stream().sorted(); }

    @Test
    void everyRouteHasAnAccessRule() {
        Set<String> actual = routes.getHandlerMethods().keySet().stream()
                .flatMap(info -> info.getMethodsCondition().getMethods().stream()
                        .flatMap(method -> info.getPatternValues().stream().map(path -> method + " " + path)))
                .filter(route -> route.contains("/api/v1"))
                .collect(Collectors.toCollection(TreeSet::new));

        Set<String> listed = Stream.of(PUBLIC, SIGNED_IN, SELLER, OWNER, ADMIN)
                .flatMap(Set::stream)
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(actual).isEqualTo(listed);
    }

    @ParameterizedTest
    @MethodSource("publicRoutes")
    void publicRoutesNeedNoSignIn(String route) throws Exception {
        assertThat(statusWhenSignedOut(route)).isNotIn(401, 403);
    }

    @ParameterizedTest
    @MethodSource("signedInRoutes")
    void otherRoutesNeedSignIn(String route) throws Exception {
        assertThat(statusWhenSignedOut(route)).isEqualTo(401);
        assertThat(statusFor(buyer, route)).isNotIn(401, 403);
    }

    @ParameterizedTest
    @MethodSource("adminRoutes")
    void adminRoutesRefuseEveryoneElse(String route) throws Exception {
        assertThat(statusWhenSignedOut(route)).isEqualTo(401);
        assertThat(statusFor(buyer, route)).isEqualTo(403);
        assertThat(statusFor(seller, route)).isEqualTo(403);
        assertThat(statusFor(saveUser(Role.ADMIN), route)).isNotIn(401, 403);
    }

    @ParameterizedTest
    @MethodSource("ownerRoutes")
    void ownerRoutesRefuseOtherUsers(String route) throws Exception {
        assertThat(statusWhenSignedOut(route)).isEqualTo(401);
        assertThat(statusFor(seller, route)).isEqualTo(403);
        assertThat(statusFor(buyer, route)).isEqualTo(200);
        assertThat(statusFor(saveUser(Role.ADMIN), route)).isEqualTo(200);
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"/api/v1/bid/user", "/api/v1/orders/user", "/api/v1/auctions/user"})
    void onlyAdminsCanAskForAnotherUsersList(String path) throws Exception {
        String buyerId = buyer.getId().toString();

        mvc.perform(get(path).param("userId", buyerId).with(as(seller))).andExpect(status().isForbidden());
        mvc.perform(get(path).param("userId", buyerId).with(as(buyer))).andExpect(status().isOk());
        mvc.perform(get(path).param("userId", buyerId).with(as(saveUser(Role.ADMIN)))).andExpect(status().isOk());
    }

    @Test
    void vendorCanReadTheAddressOfACustomerWhoOrderedFromThem() throws Exception {
        Product product = new Product();
        product.setName("Vase");
        product.setVendor(seller);
        product.setBiddingTimeLimit("2999-01-01 00:00:00");
        products.save(product);
        Order order = new Order();
        order.setProduct(product);
        order.setVendor(seller);
        order.setCustomer(buyer);
        orders.save(order);

        assertThat(statusFor(seller, "GET /api/v1/shippingaddress/{userId}")).isEqualTo(200);
        assertThat(statusFor(saveUser(Role.SELLER), "GET /api/v1/shippingaddress/{userId}")).isEqualTo(403);
    }

    @Test
    void sellerTotalsAreForSellers() throws Exception {
        assertThat(statusWhenSignedOut("GET /api/v1/auctions/totals")).isEqualTo(401);
        assertThat(statusFor(buyer, "GET /api/v1/auctions/totals")).isEqualTo(403);
        assertThat(statusFor(seller, "GET /api/v1/auctions/totals")).isEqualTo(200);
    }

    @Test
    void refusalIsReadableByTheWebClient() throws Exception {
        mvc.perform(get("/api/v1/admin/users").with(as(buyer)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("You do not have access to this resource"));
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"POST /api/v1/bid/place/1", "GET /api/v1/auctions/1", "POST /api/v1/auth/login"})
    void browsersCanStillCallTheApiFromAnotherOrigin(String route) throws Exception {
        String[] parts = route.split(" ");

        mvc.perform(options(parts[1])
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", parts[0])
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().exists("Access-Control-Allow-Origin"));
    }

    private int statusWhenSignedOut(String route) throws Exception {
        return mvc.perform(requestFor(route).with(anonymous())).andReturn().getResponse().getStatus();
    }

    private int statusFor(User caller, String route) throws Exception {
        return mvc.perform(requestFor(route).with(as(caller))).andReturn().getResponse().getStatus();
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor as(User caller) {
        return user(caller.getUsername()).roles(caller.getRole().name());
    }

    private MockHttpServletRequestBuilder requestFor(String route) {
        String[] parts = route.split(" ");
        String path = parts[1].replace("{userId}", buyer.getId().toString()).replaceAll("\\{\\w+}", "1");
        return request(HttpMethod.valueOf(parts[0]), path)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}");
    }

    private User saveUser(Role role) {
        String name = role.name().toLowerCase() + "-" + UUID.randomUUID();
        User user = new User();
        user.setUsername(name);
        user.setEmail(name + "@relic.test");
        user.setRole(role);
        user.setVerified(true);
        user.setBlocked(false);
        return users.save(user);
    }
}
