# Relic API

REST API for an online auction marketplace. Vendors list items, buyers bid on them, and the winning bid becomes an order with commission worked out.

Built with Java 17, Spring Boot 3.3, Spring Security, Spring Data JPA and PostgreSQL. The web client is [Relic](https://github.com/Jeddy2023/Relic).

## What it does

- **Auctions:** vendors create listings with images, a minimum bid and a time limit, and can close or reopen bidding
- **Bidding:** each bid must beat the current one, vendors can't bid on their own items, and unverified or blocked users can't bid
- **Notifications:** bidders are told when they're outbid, when an auction is ending, and whether they won
- **Orders:** declaring a winner creates an order with a 3% commission, which moves through payment, shipping, delivery and vendor payout
- **Accounts:** buyer and vendor sign-up, email verification codes, JWT sign-in and timed suspensions
- **Admin:** user management, revenue and bidding analytics, and an audit trail

Scheduled jobs close auctions at their time limit and lift suspensions when they end.

## How a bid works

1. The service checks the user, the auction and the amount.
2. The bid is saved as the winning bid and the item's current price is updated.
3. The previous top bid loses its winning flag and that bidder is notified.
4. The vendor and the admins are notified.

These steps run in one database transaction. See [`BiddingServiceImple.java`](src/main/java/com/example/relicv2/service/implementations/BiddingServiceImple.java).

## Run it

You need Java 17 and a PostgreSQL database. Set these environment variables:

| Variable | Purpose |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DB_DIALECT` | Database connection |
| `JWT_SECRET` | Signs access tokens |
| `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` | Image uploads |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USER`, `MAIL_PASS` | Verification emails |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Creates the first admin, only when there isn't one yet |

```bash
./mvnw spring-boot:run
```

Swagger UI is then at `http://localhost:8080/swagger-ui/index.html`.

## Tests

```bash
./mvnw test
```

The tests start their own temporary PostgreSQL, so you don't need a database for them. They cover the bidding rules, including bids placed at the same moment, and who may call each route.

## Main routes

| Prefix | Covers |
|---|---|
| `/api/v1/auth` | Sign-up, sign-in, email verification |
| `/api/v1/auctions` | Listings |
| `/api/v1/bid` | Bids, closing, reopening, declaring a winner |
| `/api/v1/orders`, `/api/v1/transactions` | Orders and payment records |
| `/api/v1/admin` | Users and analytics |
