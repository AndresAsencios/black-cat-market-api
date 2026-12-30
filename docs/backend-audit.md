# Black Cat Market backend audit

The audit started from GitHub `main` at `63c95b1`. The standalone Capstone 3 Version 7.2 Y assignment document was unavailable in the supplied workspace. The requirements below come from the audit brief, the starter source and issue templates, the supplied sibling Insomnia collection, and the API contract. The frontend and instructor bootstrap workflow were kept outside the audit changes.

## Requirements traceability

Evidence comes from source inspection, existing controller or service tests, and the new full-context H2/MockMvc tests. The H2 suite uses the existing relational test schema in MySQL compatibility mode. See [manual verification](#manual-verification) for what the embedded database cannot establish.

| Scope | Requirement and implementation | Verification and limits |
|---|---|---|
| Phase 1 categories | Public list, detail and category product filter. An unknown category returns 404, including on the nested route. An existing empty category returns an empty array. | Category MVC and service tests. Full-context test checks the nested 404. |
| Phase 1 category writes | POST 201, PUT 200, DELETE 204. Admin only. Invalid input returns 400. A category with products returns 409 and preserves the FK. | Category MVC role and CRUD tests. Full-context test checks blank name, customer denial and a real FK conflict. |
| Phase 2 search (#1) | All matching products, including non-featured, across category, subcategory, inclusive min/max and combined filters. Invalid numeric input or inverted/negative ranges return 400. | Product service regression tests. Full-context test checks inverted range. |
| Phase 2 writes (#2) | Public detail, admin create/update/delete, missing IDs return 404. Update copies editable fields including stock. Negative stock and malformed prices are rejected. Product deletion preserves cart/history FKs. | Product service stock regression, JPA product lookup, and full-context FK conflict. The HTTP regression also reads the product after explicit and omitted stock updates. Omitted stock now preserves the existing value. |
| Phase 3 cart | GET and DELETE return the caller's cart, POST starts at one or increments, PUT replaces a positive quantity. Missing products or missing cart items return 404. Mutations are transactional. | Cart MVC and service tests. Full-context tests cover a missing quantity, persisted increments, and independent user carts after checkout. The cart total derives from current prices; line amounts are rounded to cents. Sequential operations are covered. |
| Phase 4 profiles | Signed-in GET/PUT, blank profile created in the same transaction as registration, ownership from JWT principal, supplied user ID cannot select a record. Invalid email or overlong values return 400. Omitted or null fields preserve values; explicit empty strings can clear optional fields. | Profile MVC and service tests. Full-context tests cover BCrypt registration, no password in JSON, invalid email, partial update, and a conflicting user ID. |
| Phase 5 checkout | Authenticated, bodyless POST of current user's cart. Saves shipping snapshot and line price, quantity and monetary discount. Clears only that user's cart inside the same transaction. Empty cart or incomplete shipping returns 400, missing profile returns 404. | Order MVC and service tests. Full-context test checks 201, saved header/lines, only owner cart cleared, repeated sequential checkout returns 400, and a forced insert failure rolls back the header and leaves cart rows. |
| Bonus order history | GET lists only caller's headers. Detail returns order, line items, and total from stored prices/discounts and shipping. Missing or other owners' IDs return the same 404. | Order MVC and service tests. Full-context test checks changed catalog price does not alter historical total and a second customer's request is denied. |
| Delivery | README, endpoint reference, setup, test commands, ER and architecture diagrams, checkout code explanation, and 10-minute talk outline. | Screenshot checklist is ready for authentic images. Insomnia and real MySQL evidence remain a manual step. |

## Findings and disposition

| Priority | Finding | Disposition |
|---|---|---|
| P0 | Public registration could create administrators through a client-provided role. | Default registration permits only customer roles. The owner approved a course-only administrator opt-in. The included profile binds to loopback and the service refuses non-loopback configuration. Keep it off proxied or shared instances. Review any existing privileged accounts before using a previously exposed database. |
| P1 | The registration profile write could fail after the account was saved. Unknown-user login could dereference a missing user. | Registration now saves both rows in one transaction, checks confirmation, uses the configured BCrypt encoder and rejects over-limit password bytes. Unknown users are rejected through Spring Security. |
| P1 | Unknown nested categories looked like empty categories. Referenced catalog deletes and some malformed inputs could produce persistence errors. | Added category lookup, controlled catalog conflicts and request validation. Product updates use the service's 404 rather than two independent lookups. |
| P1 | Cart PUT silently defaulted an omitted quantity to one. Profile PUT could write null to non-null SQL columns. Checkout could store a blank shipping address or exceed the order address length. | Required whole-number cart quantity, partial profile preservation, profile validation, and shipping checks before checkout writes. |
| P2 | The JWT was parsed twice, token parsing exceptions could enter logs, and login DTO formatting included passwords. | Single signature and expiration validation with the expected algorithm and mandatory claims. Bearer credentials are excluded from the stored authentication object and logs. Header-based stateless authorization now explicitly permits public routes and protects catalog writes and user routes. |
| P2 | Stale OpenAPI declared required work as incomplete, omitted history, and listed outdated success codes. The prior dependency was outside the Spring Boot 4 compatibility line. | Updated and synchronized the OpenAPI documents, selected compatible Springdoc 3.2.1, and added a Maven verification workflow. The course bootstrap workflow is separate. [Springdoc compatibility matrix](https://springdoc.org/#what-is-the-compatibility-matrix-of-springdoc-openapi-with-spring-boot) |
| P2 | Rollback and credential behavior lacked a full-stack isolated test. | Added relational H2 coverage through actual security, service transactions, and FK checks. Mockito tests are still useful for targeted business logic. |
| P2 / deployment | Username pre-checks are vulnerable to a concurrent duplicate registration without a database unique constraint. Cart increments are read-modify-write. Parallel checkout calls can both read the cart before it is cleared. | Existing DB FK and cart uniqueness handle dangling rows and duplicate row creation, but do not serialize updates across requests. Before public deployment, review existing data and approve a username uniqueness migration. Add ownership-scoped concurrency and idempotency policies with MySQL integration tests before accepting parallel checkout traffic. |
| P3 | Inventory checks/deduction, payments, and idempotency keys are not in the supplied checkout requirements. | Inventory is displayed and editable in the catalog, but checkout neither checks nor decrements it. Shipping is currently zero. No payment, stock reservation, or idempotency feature was introduced. |
| P3 | Cart hydration loads each product separately and product search filters price and subcategory in memory. | Keep the simple implementation for the capstone. Consider batch reads, database-backed filters, and pagination when real workload justifies them. |

### Security and dependency boundaries

- JWT uses HS512 with a Base64 environment secret and the existing 30-hour lifetime. Existing tokens are valid until expiration unless the secret is rotated. Shared use should consider a shorter lifetime, revocation, HTTPS, and authentication rate limits.
- Endpoint CORS still accepts cross-origin callers for the supplied local workflow. The auth mechanism uses an explicit bearer header without cookies, so CSRF remains disabled. Restrict origins and decide how to expose Swagger before public deployment. [OWASP authorization guidance](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html)
- Repository methods use derived or parameter-bound queries for request data. Error bodies do not require stack traces. Avoid enabling SQL bind-value or request-body logging with real accounts.
- The tracked configuration uses environment references. A targeted Git scan found no matches for common token/private-key signatures, no tracked ignored files, and no commit adding a literal JWT signing secret under the current property name. This is a targeted scan, not proof that every secret format was absent. Course-provided BCrypt seed hashes are fixtures and should never be used for shared accounts.
- OSV flagged Spring Boot 4.0.2 dependencies and JJWT in the baseline. After the move to Spring Boot 4.1.4 on Java 17 and JJWT 0.13.0, the scan of 91 packaged dependency coordinates returned one advisory for JJWT and no others. The advisory has no patched version listed. This API accepts only bounded, compact signed tokens with HS512, disables compression, and supplies no decryption keys. The scan covers known advisories in the packaged dependencies and should be repeated before deployment. [JJWT advisory](https://github.com/advisories/GHSA-j78m-9g88-c867) · [Spring Boot 4.1.4 release](https://spring.io/blog/2026/12/17/spring-boot-4-1-4-available-now/)

## Automated verification

- Baseline at `63c95b1`: **80 tests passed** on Corretto 17.0.20.1 and Maven Wrapper 3.9.16.
- Final audit branch: **93 tests passed** in both `test` and `clean verify`, with 0 failures, 0 errors, and 0 skips. Clean verification produced the repackaged backend JAR.
- Verification runs use separate build output and an embedded database. The repository's personal MySQL database is never used by the tests. JaCoCo was left out because behavior and transactional evidence are the acceptance targets. No coverage percentage was measured.
- Verified Maven Wrapper 3.9.16 from both PowerShell and Git Bash with Java 17. The Windows launcher previously exited with a batch parse error in the current folder name. Moving its downloader outside the conditional block fixed the observed failure.
- The GitHub workflow definition runs `clean verify` on PRs and pushes to `main`, with read-only repository permissions and no course database credentials. The latest remote run inspected was [Bootstrap Capstone Project](https://github.com/AndresAsencios/black-cat-market-api/actions/runs/52673822984), which passed and seeds issues. A test CI run requires publishing the branch and opening a PR.

## Manual verification

Port 3307 had a local listener, but the task shell had neither `DB_PASSWORD` nor `JWT_SECRET`. The development server and MySQL data were left untouched.

1. Use a disposable MySQL instance on port 3307 with the course grocery schema. The supplied script drops and recreates its database, so import only into a fresh disposable instance. Set local credentials and JWT secret privately, start the API on 8080, and open Swagger UI.
2. In Insomnia, run category CRUD and product regressions. Check public reads, customer write denial, administrator writes, lookup of an unknown category and its products, invalid search ranges, full stock update and a fresh GET. Verify a product's category and SQL FK constraints, then try deleting a category containing products and a product referenced by a cart or order. Expect 409 for both deletes.
3. Use two disposable users. Verify private profile/cart endpoints without a bearer token return 401. Update only one user's profile, include the other user's ID in the payload, and confirm the other account is untouched. Add the same product twice, restart the API with the same local secret, and confirm the cart persists. Send missing, zero, and negative quantities and verify each returns 400 without changing the cart.
4. Checkout using a filled shipping profile, with no body. Verify order and order-line rows and an empty cart for the buyer. Check that the other account's cart is unchanged and that both GET routes enforce ownership. Verify 400 on a repeat checkout of the now-empty cart. Change the product price and verify the existing order's stored sales price and total remain fixed.
5. Capture the real screenshots listed in the README. Save the regression results and rehearse the 10-minute presentation. Concurrent writes and MySQL-specific lock behavior need separate testing with disposable data before any public deployment.

## GitHub follow-up

At audit time the repository had no open PRs. PRs #17–#24 were merged. Issues #3, #9–#13 are closed/Done, consistent with source and available evidence. Issues #1 and #2 are still open despite merged regressions in PR #19. Review their acceptance criteria against the tests and close them after the owner confirms the manual evidence. Issues #6–#8 are actionable on this audit branch and should stay open until the fixes merge and the MySQL/Insomnia smoke check is recorded. #5 can close when seeded local startup is recorded. #14–#16 still need genuine screenshots, final evidence and the presentation. #4 is an optional enhancement. No duplicate issues were found, and the board was reviewed without writes.

## Readiness checklist

- [x] Catalog, account, cart, profile, checkout, and history endpoints are implemented.
- [x] Required product fixes and regression tests are present.
- [x] Default registration protects the admin role and supports an isolated course exercise.
- [x] OpenAPI, architecture, database relationships, and local setup are documented.
- [x] Full Maven test suite and clean verification build passed.
- [ ] Finish the local MySQL and Insomnia smoke check with the final branch.
- [ ] Capture authentic screenshots and prepare the final demonstration.
- [ ] Publish with approval, then verify the first GitHub Actions run.
- [ ] Before public deployment, resolve or explicitly accept the concurrency, auth and dependency items above.

## Change inventory and review handoff

| Directory | Modified files |
|---|---|
| Repository root | `README.md`, `openapi.yaml`, `pom.xml`, `mvnw.cmd` |
| `src/main/java/org/yearup/controllers` | `AuthenticationController.java`, `CategoriesController.java`, `OrdersController.java`, `ProductsController.java`, `ProfileController.java`, `ShoppingCartController.java` |
| `src/main/java/org/yearup/models` | `Category.java`, `Product.java`, `Profile.java`, `authentication/LoginDto.java`, `authentication/RegisterUserDto.java` |
| `src/main/java/org/yearup/security` | `SecurityUtils.java`, `UserModelDetailsService.java`, `WebSecurityConfig.java`, `jwt/JWTFilter.java`, `jwt/TokenProvider.java` |
| `src/main/java/org/yearup/service` | `CategoryService.java`, `OrderService.java`, `ProductService.java`, `ProfileService.java`, `ShoppingCartService.java`, `UserService.java` |
| Resources | `src/main/resources/application.properties`, `src/main/resources/static/openapi.yaml`, `src/test/resources/application.properties` |

New files:

- `.github/workflows/backend-ci.yml`
- `docs/backend-audit.md`
- `src/main/resources/application-course-admin.properties`
- `src/test/java/org/yearup/BackendIntegrationTest.java`
- `src/test/java/org/yearup/security/TokenProviderTest.java`
- `src/test/java/org/yearup/service/CourseRegistrationTest.java`

Suggested commit groups:

1. `fix(auth): secure course registration and bearer authentication`
2. `fix(api): validate catalog, cart, profile and checkout requests`
3. `build: align runtime dependencies and add backend verification`
4. `docs: document Black Cat Market API and capstone evidence`

Suggested pull request title: **Finalize the Black Cat Market backend for storefront integration**

Suggested description:

> Harden default customer registration and retain an isolated course administrator workflow. Validate catalog, cart, profile and checkout inputs while keeping successful response formats. Add embedded rollback and ownership coverage, align Spring Boot and Swagger, fix the Windows wrapper, and document local setup and the capstone requirements. Real MySQL and Insomnia smoke tests and actual screenshots remain submission tasks.
