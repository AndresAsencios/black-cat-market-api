# Black Cat Market API

Black Cat Market is a grocery e-commerce REST API developed by **Andres Asencios** for Year Up United / Pluralsight Capstone 3, *E-Commerce API and Site* (Version 7.2 Y). Its name comes from Andres's two black cats, Merlin and Panzer.

The API serves the [Black Cat Market storefront](https://github.com/AndresAsencios/black-cat-market-web), from browsing groceries to checkout and order history.

[Project structure](#project-structure) · [Setup](#local-setup) · [API reference](#api-reference) · [Testing](#testing) · [Database](#database-design) · [Audit and traceability](docs/backend-audit.md) · [Developer](#developer)

## Features

- Public category and product browsing, combined product filters, and administrator catalog management.
- BCrypt password hashing, JWT sign-in, and role-based catalog permissions.
- Persistent, per-user shopping carts with quantity changes, individual removal, and clearing, plus profile updates.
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

## Project structure

Black Cat Market is split across two independent GitHub repositories. [`black-cat-market-api`](https://github.com/AndresAsencios/black-cat-market-api) holds the Spring Boot REST API, MySQL setup scripts, and backend tests. [`black-cat-market-web`](https://github.com/AndresAsencios/black-cat-market-web) holds the storefront, which calls the API over HTTP.

The `repository` package contains the DAO interfaces. Spring Data JPA supplies their implementations at runtime, and Hibernate uses the configured MySQL datasource.

```text
.
├── .github/
│   ├── capstone-issues/  # Capstone issue templates
│   │   ├── 01-bug-search.md
│   │   └── 02-bug-update.md
│   └── workflows/  # GitHub Actions workflows
│       ├── backend-ci.yml  # Runs Maven verification
│       └── bootstrap-capstone-project.yml  # Creates starter issues
├── .mvn/
│   └── wrapper/  # Maven Wrapper configuration
│       ├── maven-wrapper.jar  # Checked-in wrapper bootstrap
│       └── maven-wrapper.properties  # Maven distribution settings
├── database/  # Instructor-provided MySQL scripts
│   ├── create_database_clothingstore.sql
│   ├── create_database_easyshop.sql
│   ├── create_database_grocerystore.sql  # Grocery schema and seed data
│   ├── create_database_recordshop.sql
│   └── create_database_videogamestore.sql
├── docs/
│   ├── screenshots/  # Backend verification screenshots
│   └── backend-audit.md  # Audit and verification notes
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── org/
│   │   │       └── yearup/
│   │   │           ├── controllers/  # REST endpoints
│   │   │           │   ├── AuthenticationController.java
│   │   │           │   ├── CategoriesController.java
│   │   │           │   ├── OrdersController.java
│   │   │           │   ├── ProductsController.java
│   │   │           │   ├── ProfileController.java
│   │   │           │   └── ShoppingCartController.java
│   │   │           ├── models/  # Domain entities and response models
│   │   │           │   ├── authentication/  # Login, registration, and authority types
│   │   │           │   │   ├── Authority.java
│   │   │           │   │   ├── LoginDto.java
│   │   │           │   │   ├── LoginResponseDto.java
│   │   │           │   │   └── RegisterUserDto.java
│   │   │           │   ├── CartItem.java
│   │   │           │   ├── Category.java
│   │   │           │   ├── Order.java
│   │   │           │   ├── OrderDetails.java
│   │   │           │   ├── OrderLineItem.java
│   │   │           │   ├── Product.java
│   │   │           │   ├── Profile.java
│   │   │           │   ├── ShoppingCart.java
│   │   │           │   ├── ShoppingCartItem.java
│   │   │           │   └── User.java
│   │   │           ├── repository/  # Spring Data JPA DAO interfaces
│   │   │           │   ├── CategoryRepository.java
│   │   │           │   ├── OrderLineItemRepository.java
│   │   │           │   ├── OrderRepository.java
│   │   │           │   ├── ProductRepository.java
│   │   │           │   ├── ProfileRepository.java
│   │   │           │   ├── ShoppingCartRepository.java
│   │   │           │   └── UserRepository.java
│   │   │           ├── security/  # Spring Security and access handling
│   │   │           │   ├── jwt/  # JWT request filter and token provider
│   │   │           │   │   ├── JWTFilter.java
│   │   │           │   │   └── TokenProvider.java
│   │   │           │   ├── JwtAccessDeniedHandler.java
│   │   │           │   ├── JwtAuthenticationEntryPoint.java
│   │   │           │   ├── SecurityUtils.java
│   │   │           │   ├── UserModelDetailsService.java
│   │   │           │   ├── UserNotActivatedException.java
│   │   │           │   └── WebSecurityConfig.java  # Security configuration
│   │   │           ├── service/  # Business logic and transactions
│   │   │           │   ├── CategoryService.java
│   │   │           │   ├── OrderService.java
│   │   │           │   ├── ProductService.java
│   │   │           │   ├── ProfileService.java
│   │   │           │   ├── ShoppingCartService.java
│   │   │           │   └── UserService.java
│   │   │           └── ECommerceApplication.java  # Spring Boot entry point
│   │   └── resources/  # Runtime resources
│   │       ├── static/
│   │       │   └── openapi.yaml  # OpenAPI served by the application
│   │       ├── application-course-admin.properties  # Optional course admin profile
│   │       ├── application.properties  # Main application configuration
│   │       ├── banner-blackcatmarket.txt  # Black Cat Market startup banner
│   │       ├── banner-clothingstore.txt
│   │       ├── banner-easyshop.txt
│   │       ├── banner-grocerystore.txt
│   │       ├── banner-recordshop.txt
│   │       ├── banner-videogamestore.txt
│   │       └── banner.txt
│   └── test/
│       ├── java/
│       │   └── org/
│       │       └── yearup/
│       │           ├── controllers/  # HTTP controller tests
│       │           │   ├── CategoriesControllerTest.java
│       │           │   ├── OrdersControllerTest.java
│       │           │   ├── ProfileControllerTest.java
│       │           │   └── ShoppingCartControllerTest.java
│       │           ├── repository/  # JPA repository tests
│       │           │   └── ProductRepositoryTest.java
│       │           ├── security/  # JWT tests
│       │           │   └── TokenProviderTest.java
│       │           ├── service/  # Service and registration tests
│       │           │   ├── CategoryServiceTest.java
│       │           │   ├── CourseRegistrationTest.java
│       │           │   ├── OrderServiceTest.java
│       │           │   ├── ProductServiceTest.java
│       │           │   ├── ProfileServiceTest.java
│       │           │   └── ShoppingCartServiceTest.java
│       │           └── BackendIntegrationTest.java  # API integration tests with H2
│       └── resources/  # Test configuration and SQL fixtures
│           ├── application.properties
│           ├── test-data.sql
│           └── test-insert-data.sql
├── .gitignore  # Git exclusions
├── mvnw  # Maven Wrapper for Unix and Git Bash
├── mvnw.cmd  # Maven Wrapper for Windows
├── openapi.yaml  # OpenAPI specification
├── pom.xml  # Maven build and dependencies
└── README.md  # Setup and API guide
```

## Local setup

### Prerequisites and clone

- JDK 17, with `JAVA_HOME` pointing to it. Check `java -version` before starting.
- MySQL Server on **localhost:3307** and either the MySQL CLI or MySQL Workbench.
- Git and a shell, or IntelliJ IDEA with its project SDK set to Java 17. The repository includes the Maven Wrapper.

```bash
git clone https://github.com/AndresAsencios/black-cat-market-api.git
cd black-cat-market-api
```

### Import the instructor database

Use the original [grocery database script](database/create_database_grocerystore.sql). Open and run it in MySQL Workbench on a fresh local instance, or import it from Git Bash with an account allowed to create the database:

```bash
mysql --host=127.0.0.1 --port=3307 --user=root --password < database/create_database_grocerystore.sql
```

The script **drops and recreates `grocerystore`**. Run it only when that database is disposable. If your original instructor database is already loaded, skip the import. The application uses the existing schema because Hibernate schema generation is disabled. Use a database account with only the permissions the application needs for routine operation. Keep the supplied seed accounts and sample credentials local.

### Environment variables

Set these in the shell that launches the application or in a private IntelliJ run configuration. The API listens on **http://localhost:8080** by default.

| Variable | Local configuration |
|---|---|
| `DB_NAME` | Optional. Defaults to `grocerystore`, the schema name in the instructor script. |
| `DB_USERNAME` | Optional. Defaults to `root` for starter compatibility. Set it to your local application account when available. |
| `DB_PASSWORD` | Required. Use the private password for that MySQL account. |
| `JWT_SECRET` | Required. Use a private Base64 value that decodes to at least 64 cryptographically random bytes. Reuse the local value across restarts to keep unexpired tokens valid. |

### Command-line startup

From the repository root, use Git Bash with OpenSSL installed:

```bash
export DB_NAME='grocerystore'
export DB_USERNAME='your-local-mysql-user'
read -rsp 'Local MySQL password: ' DB_PASSWORD
echo
export DB_PASSWORD
export JWT_SECRET="$(openssl rand -base64 64 | tr -d '\r\n')"
./mvnw spring-boot:run
```

PowerShell example:

```powershell
$env:DB_NAME = 'grocerystore'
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

### IntelliJ startup

1. Open the repository as a Maven project and set the project SDK to Java 17.
2. Create a local **Application** run configuration for `org.yearup.ECommerceApplication` with the project SDK and repository root as the working directory.
3. Set the database variables and the generated `JWT_SECRET` under **Environment variables**. Keep **Store as project file** disabled so credentials stay in your local configuration.
4. Start the application and open [Swagger UI](http://localhost:8080/swagger-ui.html) or request [the public products endpoint](http://localhost:8080/products).

### Optional course administrator profile

Use the default profile for grading and normal storefront development. Existing seeded administrators can sign in normally, and public requests for an administrator role return **403** under the default configuration.

[`application-course-admin.properties`](src/main/resources/application-course-admin.properties) exists solely for the instructor's administrator-registration example. It binds the application to `127.0.0.1` and lets callers on that instance register administrators. Enable it explicitly with `SPRING_PROFILES_ACTIVE=course-admin` only for a short exercise against a disposable local database. Keep it off shared hosts and reverse proxies. Stop the application and clear the profile afterward. Any administrator accounts created during the exercise remain in that database.

## API reference

Swagger UI is at `http://localhost:8080/swagger-ui.html`. The maintained [OpenAPI specification](openapi.yaml) is served at `/openapi.yaml`. Public reads need no token. Use a customer or administrator token for routes marked **Signed in**. All such routes scope resources to the caller.

| Method | Endpoint | Access | Successful response and request notes |
|---|---|---|---|
| POST | `/register` | Public | **201**. Send username, password, confirmPassword, role. Use `ROLE_USER` by default. |
| POST | `/login` | Public | **200**. Send username and password. JWT is in the response body and Authorization header. |
| GET | `/categories`, `/categories/{id}` | Public | **200** list or detail. |
| GET | `/categories/{categoryId}/products` | Public | **200** scoped list, including an empty list for an existing category. Unknown ID returns **404**. |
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

### JWT and password handling

Registration verifies password confirmation and stores a salted BCrypt hash. Passwords and hashes are excluded from API responses. Login issues a signed HS512 JWT with a configured lifetime of 30 hours. Send it as `Authorization: Bearer <JWT_TOKEN>` on protected requests. Spring Security validates the signature and expiration and applies the route's access rules. The API uses stateless bearer authentication.

Use a disposable account for the following examples. Keep real passwords and tokens out of shell history, screenshots, and commits.

```bash
curl -i http://localhost:8080/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"<LOCAL_USER>","password":"<LOCAL_PASSWORD>"}'

curl -i http://localhost:8080/cart \
  -H 'Authorization: Bearer <JWT_TOKEN>'
```

## Testing

Use `./mvnw test` and `./mvnw clean verify` in Git Bash, or `.\mvnw.cmd test` and `.\mvnw.cmd clean verify` in PowerShell. Surefire writes reports in `target/surefire-reports`. Mockito tests check service behavior, MVC slices check HTTP mappings and permissions, and the full-context H2 suite exercises real authentication, persistence, and checkout rollback. Test banners are disabled. See [verification evidence and manual checks](docs/backend-audit.md) for results and coverage boundaries.

Submission verification on Java 17 used `clean verify` with an isolated H2 database and passed **97 tests, with zero failures, errors, or skips**. No line coverage percentage was measured.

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

These images document the backend API. The capstone presentation focuses on the storefront.

## Shopping cart and transactional checkout

Cart rows persist in MySQL and are unique per user and product. Cart operations derive the user from the signed-in identity. Removing one product deletes its cart row, preserves the catalog product, and returns the updated cart total. An absent item leaves the cart unchanged.

### Checkout implementation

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

**Engineering takeaway:** The rollback test checks persisted state after failure. This verifies that the order and cart remain consistent across the transaction boundary.

## Known limitations and future improvements

- Checkout records the order without reserving or decrementing stock. Payment, shipping fulfillment, and inventory reservation are future work.
- Concurrent cart updates, duplicate checkout prevention, and database-enforced username uniqueness need design and verification before shared deployment.
- Review CORS origins, Swagger exposure, HTTPS, token lifetime, and dependency advisories before public deployment. The [backend audit](docs/backend-audit.md) records the security and verification boundaries.

## Developer

**Andres Asencios** · [GitHub](https://github.com/AndresAsencios) · [LinkedIn](https://www.linkedin.com/in/andres-asensios/)

## Acknowledgments

Thanks to Year Up United and Pluralsight for the capstone curriculum and supplied starter code. The original starter materials remain attributable to their respective authors.
