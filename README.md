# Black Cat Market API

Black Cat Market is a grocery e-commerce REST API developed by **Andres Asencios** for Year Up United / Pluralsight Capstone 3, *E-Commerce API and Site* (Version 7.2 Y). Its name comes from Andres's two black cats, Merlin and Panzer.

[Setup](#local-setup) · [API reference](#api-reference) · [Testing](#testing) · [Database](#database-design) · [Audit and traceability](docs/backend-audit.md)

## Features

- Public category and product browsing, combined product filters, and administrator catalog management.
- BCrypt password hashing, JWT sign-in, and role-based catalog permissions.
- Persistent, per-user shopping carts and profile updates.
- Transactional checkout with saved shipping details, price snapshots, and cart clearing on success.
- Authenticated order history and order details with totals calculated from stored prices.

## Stack and architecture

The verified stack uses Corretto Java 17.0.20.1, Spring Boot 4.1.4, Maven Wrapper 3.9.16, Spring MVC, Spring Security 7.1.4, Spring Data JPA 4.1.4, Hibernate 7.4.18.Final, JJWT 0.13.0, springdoc-openapi 3.2.1, and MySQL Connector/J 26.10.0. Automated tests use JUnit Jupiter 6.0.3, Mockito 5.23.0, MockMvc, and H2 2.4.240.

```mermaid
flowchart LR
    Client --> Security["JWT filter and route access"]
    Security --> Controller
    Controller --> Service["Service and transaction boundary"]
    Service --> Repository["Spring Data JPA repository"]
    Repository --> DB[("MySQL development database")]
```

Public catalog reads pass through the same security chain. On protected routes, the application derives the user from the bearer token. Profile, cart, and order requests use that identity to scope database operations. Tests use in-memory H2 with synthetic data and, for full-context tests, a generated test signing key.

## Database design

Relationships below come from [the grocery MySQL script](database/create_database_grocerystore.sql). JPA models store the foreign-key IDs directly. MySQL enforces the relationships.

```mermaid
erDiagram
    categories ||--o{ products : contains
    users ||--o| profiles : has
    users ||--o{ shopping_cart : owns
    products ||--o{ shopping_cart : appears_in
    users ||--o{ orders : places
    orders ||--o{ order_line_items : contains
    products ||--o{ order_line_items : referenced_by
```

| Table | Purpose and constraints |
|---|---|
| `categories` | Product group with generated `category_id`. |
| `products` | Catalog entry with a category FK, stock, and `DECIMAL(10,2)` price. |
| `users` | Generated user ID, username, BCrypt hash, and role. The supplied schema has no unique username constraint. |
| `profiles` | Contact and shipping fields. `user_id` is both primary key and FK. |
| `shopping_cart` | Generated row ID, user and product FKs, and quantity. The pair `(user_id, product_id)` is unique. |
| `orders` | Owner FK, date, copied shipping address, and `DECIMAL(10,2)` shipping amount. |
| `order_line_items` | Order and product FKs, quantity, and `DECIMAL(10,2)` purchase price and line discount. |

```text
src/main/java/org/yearup/
  controllers/    HTTP endpoints
  service/        Business logic and transactions
  repository/     Spring Data JPA access
  models/         Entities, responses and authentication DTOs
  security/       Spring Security and JWT
src/main/resources/   Application settings, banner and served OpenAPI
src/test/             Unit, MVC, and isolated persistence tests
database/             Instructor-provided MySQL scripts
docs/                 Requirements and audit evidence
.github/workflows/    Instructor bootstrap and backend verification
```

## Local setup

1. Clone the repository and select a JDK 17 installation. Confirm `java -version` and `./mvnw -v` (Git Bash) or `.\mvnw.cmd -v` (PowerShell).
2. Start MySQL on **3307**. For a **new disposable database only**, import [create_database_grocerystore.sql](database/create_database_grocerystore.sql). It drops and recreates `grocerystore`. Keep existing databases untouched. From Git Bash on a fresh instance, run `mysql -h 127.0.0.1 -P 3307 -u root -p < database/create_database_grocerystore.sql`. Use a limited database account for the running API where possible.
3. Set the environment variables below in the shell or a private IntelliJ run configuration, then start the API. The default is **http://localhost:8080**.

| Variable | Local configuration |
|---|---|
| `DB_NAME` | Defaults to `grocerystore`. |
| `DB_USERNAME` | Defaults to `root` for compatibility with the starter. Prefer your own local account. |
| `DB_PASSWORD` | Set privately. |
| `JWT_SECRET` | Set privately to Base64 encoding of at least 64 cryptographically random bytes. Keep the same local value across restarts if you want existing tokens to remain valid. |

Git Bash example with OpenSSL installed:

```bash
git clone https://github.com/AndresAsencios/black-cat-market-api.git
cd black-cat-market-api
export DB_USERNAME='your-local-mysql-user'
read -rsp 'Local MySQL password: ' DB_PASSWORD; echo
export DB_PASSWORD
export JWT_SECRET="$(openssl rand -base64 64 | tr -d '\r\n')"
./mvnw spring-boot:run
```

PowerShell example:

```powershell
$env:DB_USERNAME = 'your-local-mysql-user'
$mysqlCredential = Get-Credential -UserName $env:DB_USERNAME -Message 'Local MySQL credentials'
$env:DB_PASSWORD = $mysqlCredential.GetNetworkCredential().Password
$jwtBytes = [byte[]]::new(64)
$jwtRandom = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try {
    $jwtRandom.GetBytes($jwtBytes)
    $env:JWT_SECRET = [Convert]::ToBase64String($jwtBytes)
} finally {
    $jwtRandom.Dispose()
}
.\mvnw.cmd spring-boot:run
```

An existing seeded course administrator can log in normally. To create an administrator through the course registration example, activate the `course-admin` profile temporarily in a disposable local setup. In PowerShell set `$env:SPRING_PROFILES_ACTIVE = 'course-admin'`. In Git Bash use `SPRING_PROFILES_ACTIVE=course-admin ./mvnw spring-boot:run`. This profile binds to loopback. Keep it off shared hosts and reverse proxies, then stop the process and clear the profile after the exercise. Use the default profile for frontend development.

## API reference

Swagger UI is at `http://localhost:8080/swagger-ui.html`. The maintained [OpenAPI specification](openapi.yaml) is served at `/openapi.yaml`. Public reads need no token. Use a customer or administrator token for routes marked **Signed in**. All such routes scope resources to the caller.

| Method | Endpoint | Access | Successful response and request notes |
|---|---|---|---|
| POST | `/register` | Public | **201**. Send username, password, confirmPassword, role. Use `ROLE_USER` by default. |
| POST | `/login` | Public | **200**. Send username and password. JWT is in the response body and Authorization header. |
| GET | `/categories`, `/categories/{id}` | Public | **200** list or detail. |
| GET | `/categories/{id}/products` | Public | **200** scoped list, including an empty list for an existing category. Unknown ID returns **404**. |
| POST / PUT / DELETE | `/categories` for POST, `/categories/{id}` for PUT and DELETE | Admin | **201 / 200 / 204**. Send name and optional description for writes. A referenced category returns **409** on delete. |
| GET | `/products`, `/products/{id}` | Public | **200**. Optional search parameters are `cat`, `minPrice`, `maxPrice`, and `subCategory`. Bounds are inclusive and subcategory matching is case-insensitive. |
| POST / PUT / DELETE | `/products` for POST, `/products/{id}` for PUT and DELETE | Admin | **201 / 200 / 204**. Omitted stock defaults to zero on create and is preserved on update. Referenced products return **409** on delete. |
| GET / DELETE | `/cart` | Signed in | **200** cart. DELETE returns an empty cart. |
| POST / PUT | `/cart/products/{productId}` | Signed in | **201 / 200** with updated cart. POST takes no body and adds or increments. PUT takes `{"quantity":2}`. |
| DELETE | `/cart/products/{productId}` | Signed in | **200** with the updated cart and recalculated total. An absent item leaves the cart unchanged. |
| GET / PUT | `/profile` | Signed in | **200** profile. The authenticated account determines the record. Omitted or null fields preserve values. Explicit empty strings clear optional fields. |
| POST | `/orders` | Signed in | **201** order header. No body. Empty cart or incomplete shipping details return **400**. |
| GET | `/orders` | Signed in | **200** list of the caller’s order headers. |
| GET | `/orders/{orderId}` | Signed in | **200** with `order`, `lineItems`, and `total`. Missing orders and orders owned by others return **404**. |

### JWT example

Use a disposable account and keep real passwords and tokens out of shell history, screenshots, and commits.

```bash
curl -i http://localhost:8080/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"<LOCAL_USER>","password":"<LOCAL_PASSWORD>"}'

curl -i http://localhost:8080/cart \
  -H 'Authorization: Bearer <JWT_TOKEN>'
```

## Testing

Use `./mvnw test` and `./mvnw clean verify` in Git Bash, or `.\mvnw.cmd test` and `.\mvnw.cmd clean verify` in PowerShell. Surefire writes reports in `target/surefire-reports`. Mockito tests check service behavior, MVC slices check HTTP mappings and permissions, and the full-context H2 suite exercises real authentication, persistence, and checkout rollback. Test banners are disabled. See [verification evidence and manual checks](docs/backend-audit.md) for results and coverage boundaries.

The backend audit passed **93 automated tests** with zero failures, errors, or skips. Maven `clean verify` and [GitHub Actions Backend CI](https://github.com/AndresAsencios/black-cat-market-api/actions/runs/52681075708) passed. No line coverage percentage was measured.

The core Phase 1–5 Insomnia workflows, order history, and order details passed against the isolated `grocerystore_smoke_pr25` MySQL database. The original development database was preserved. See the [manual verification results](docs/backend-audit.md#manual-verification) and [repeatable smoke checks](docs/backend-audit.md#repeatable-smoke-checks). The starter collection may contain course sample credentials. Keep those local.

## Application screenshots

The following screenshots were captured during manual API regression testing against an isolated MySQL database.

### Product Search and Filtering

Successful combined category and price filtering using Insomnia.

![Product filtering](docs/screenshots/product-filtering.webp)

### Authentication and Authorization

Public administrator registration is rejected with HTTP 403 Forbidden.

![Administrator registration blocked](docs/screenshots/admin-registration-blocked.webp)

### Persistent Shopping Cart

Authenticated shopping cart retrieval with product details, quantities, and calculated totals.

![Shopping cart](docs/screenshots/shopping-cart.webp)

### Checkout and Order Management

Successful retrieval of an existing order, including its historical prices and line items.

![Order details](docs/screenshots/order-details.webp)

### Historical Price Preservation

The current catalog price was reduced from $499.99 to $399.99. The completed order retained the $499.99 purchase price and its $502.78 total.

![Historical pricing](docs/screenshots/historical-price.webp)

### Additional Verification Evidence

- [Persistent cart after application restart](docs/screenshots/cart-after-restart.webp)
- [MySQL order records](docs/screenshots/mysql-orders.webp)
- [MySQL order line items](docs/screenshots/mysql-order-line-items.webp)

All records shown are disposable test data, including product names and prices modified during regression testing.

The storefront screenshots and final presentation preparation are still pending.

## Interesting code: transactional checkout

[OrderService#createOrder](src/main/java/org/yearup/service/OrderService.java#L45) turns a cart into a durable order. After checking the cart and shipping profile, the `@Transactional` method saves the order header, uses its generated ID on each line, and clears the cart:

```java
Order savedOrder = orderRepository.save(order);

for (ShoppingCartItem cartItem : cart.getItems().values())
{
    OrderLineItem lineItem = new OrderLineItem();
    lineItem.setOrderId(savedOrder.getOrderId());
    lineItem.setProductId(cartItem.getProductId());
    lineItem.setSalesPrice(cartItem.getProduct().getPrice());
    lineItem.setQuantity(cartItem.getQuantity());

    BigDecimal subtotal = cartItem.getProduct().getPrice()
            .multiply(BigDecimal.valueOf(cartItem.getQuantity()));
    lineItem.setDiscount(subtotal.subtract(cartItem.getLineTotal()));
    orderLineItemRepository.save(lineItem);
}

shoppingCartService.clearCart(userId);
return savedOrder;
```

Each line stores the purchase price, quantity, and monetary discount using `BigDecimal` for money. Historical totals therefore use the saved prices when catalog prices change. `clearCart` joins the checkout transaction, so a database error rolls back the order header and lines and keeps the original cart. The H2 integration test forces a line insert to fail, then queries the database to verify that the order did not persist and the cart still exists.

**Presentation takeaway:** I learned to test transaction behavior by looking at persisted state after failure. A mock can show that a method was called, while the rollback test establishes what survived the transaction. For the 10-minute presentation, reserve roughly two minutes for architecture and setup, four for category, product and cart workflows, two for checkout and this code, and two for regression and rollback evidence.

## Frontend and roadmap

The storefront is a separate project planned as `black-cat-market-web`. Start integration against a local API and verify the supplied request flows. The [audit](docs/backend-audit.md) tracks submission evidence and priorities for a shared deployment, including tighter CORS, database uniqueness for usernames, and concurrent cart or checkout handling. Inventory reservation, payment, shipment processing, and an AI grocery assistant are future features.

## Acknowledgments

Thanks to Year Up United and Pluralsight for the capstone curriculum and supplied starter code. The original starter materials remain attributable to their respective authors.
