package org.yearup;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.yaml.snakeyaml.Yaml;
import org.yearup.models.Order;
import org.yearup.service.OrderService;
import org.yearup.service.ShoppingCartService;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:blackcat-audit;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:test-data.sql",
        "jwt.token-timeout-seconds=300",
        "springdoc.swagger-ui.url=/openapi.yaml"
})
@AutoConfigureMockMvc
class BackendIntegrationTest
{
    private static final String PASSWORD = "test-fixture-password";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired OrderService orders;
    @Autowired ShoppingCartService carts;

    @DynamicPropertySource
    static void tokenSecret(DynamicPropertyRegistry properties)
    {
        byte[] key = new byte[64];
        new SecureRandom().nextBytes(key);
        String encodedKey = Base64.getEncoder().encodeToString(key);
        properties.add("jwt.secret", () -> encodedKey);
    }

    @Test
    void registrationAndLoginUseRealCredentialsAndDoNotExposePasswords() throws Exception
    {
        mvc.perform(post("/register").contentType(APPLICATION_JSON)
                        .content(registration("test-customer", "USER", PASSWORD)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.authorities[0].name").value("ROLE_USER"));
        String storedHash = db.queryForObject("select hashed_password from users where username = ?",
                String.class, "test-customer");
        assertThat(passwordEncoder.matches(PASSWORD, storedHash)).isTrue();

        String bearer = login("test-customer");
        mvc.perform(get("/profile").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.address").value(""));
        mvc.perform(post("/categories").header("Authorization", bearer)
                        .contentType(APPLICATION_JSON).content("{\"name\":\"Forbidden\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/cart").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/login").contentType(APPLICATION_JSON)
                        .content("{\"username\":\"no-such-user\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void publicRegistrationRejectsAdminAndPasswordMismatch() throws Exception
    {
        mvc.perform(post("/register").contentType(APPLICATION_JSON)
                        .content(registration("attempted-admin", "ROLE_ADMIN", PASSWORD)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/register").contentType(APPLICATION_JSON)
                        .content(registration("mismatch", "ROLE_USER", "other")))
                .andExpect(status().isBadRequest());
        assertThat(count("select count(*) from users where username in ('attempted-admin', 'mismatch')")).isZero();
    }

    @Test
    void profileUpdatesIgnoreSuppliedOwnerAndPreserveOmittedFields() throws Exception
    {
        String owner = fixtureUser("profile-owner", "ROLE_USER");
        int otherId = userId(fixtureUser("profile-other", "ROLE_USER"));
        String bearer = login(owner);
        mvc.perform(put("/profile").header("Authorization", bearer).contentType(APPLICATION_JSON)
                        .content("{\"userId\":%s,\"firstName\":\"Updated\"}".formatted(otherId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userId(owner)))
                .andExpect(jsonPath("$.address").value("1 Test Street"));
        assertThat(db.queryForObject("select first_name from profiles where user_id = ?", String.class, otherId))
                .isEqualTo("Test");
        mvc.perform(put("/profile").header("Authorization", bearer).contentType(APPLICATION_JSON)
                        .content("{\"email\":\"invalid-email\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void validationAndForeignKeysReturnClientErrors() throws Exception
    {
        String administrator = login(fixtureUser("audit-admin", "ROLE_ADMIN"));
        int categoryId = fixtureCategory("conflict");
        int productId = fixtureProduct(categoryId, "referenced");
        int userId = userId(fixtureUser("audit-cart-owner", "ROLE_USER"));
        carts.addProduct(userId, productId);

        mvc.perform(delete("/categories/{id}", categoryId).header("Authorization", administrator))
                .andExpect(status().isConflict());
        mvc.perform(delete("/products/{id}", productId).header("Authorization", administrator))
                .andExpect(status().isConflict());
        mvc.perform(get("/categories/{id}/products", Integer.MAX_VALUE)).andExpect(status().isNotFound());
        mvc.perform(get("/products").param("minPrice", "5").param("maxPrice", "1"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/categories").header("Authorization", administrator)
                        .contentType(APPLICATION_JSON).content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/cart/products/{id}", productId).header("Authorization", login("audit-cart-owner"))
                        .contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/cart/products/{id}", productId).header("Authorization", login("audit-cart-owner"))
                        .contentType(APPLICATION_JSON).content("{\"quantity\":2.5}"))
                .andExpect(status().isBadRequest());
        assertThat(carts.getByUserId(userId).getItems().get(productId).getQuantity()).isEqualTo(1);
    }

    @Test
    void checkoutPersistsSnapshotsClearsOnlyOwnerCartAndProtectsHistory() throws Exception
    {
        String owner = fixtureUser("checkout-owner", "ROLE_USER");
        String other = fixtureUser("checkout-other", "ROLE_USER");
        int ownerId = userId(owner);
        int otherId = userId(other);
        int categoryId = fixtureCategory("checkout");
        int productId = fixtureProduct(categoryId, "checkout product");
        carts.addProduct(ownerId, productId);
        carts.addProduct(ownerId, productId);
        carts.addProduct(otherId, productId);

        String bearer = login(owner);
        mvc.perform(post("/orders").header("Authorization", bearer))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.address").value("1 Test Street"));
        Order order = orders.getByUserId(ownerId).get(0);
        assertThat(carts.getByUserId(ownerId).getItems()).isEmpty();
        assertThat(carts.getByUserId(otherId).getItems()).containsKey(productId);
        db.update("update products set price = 9.99 where product_id = ?", productId);

        var details = orders.getOrderDetails(ownerId, order.getOrderId());
        assertThat(details.lineItems()).singleElement().satisfies(line -> {
            assertThat(line.getSalesPrice()).isEqualByComparingTo("3.25");
            assertThat(line.getQuantity()).isEqualTo(2);
            assertThat(line.getDiscount()).isEqualByComparingTo(BigDecimal.ZERO);
        });
        assertThat(details.total()).isEqualByComparingTo("6.50");
        mvc.perform(get("/orders/{id}", order.getOrderId()).header("Authorization", login(other)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/orders").header("Authorization", bearer)).andExpect(status().isBadRequest());
    }

    @Test
    void productUpdatePersistsExplicitStockAndPreservesItWhenOmitted() throws Exception
    {
        String admin = login(fixtureUser("product-admin", "ROLE_ADMIN"));
        int categoryId = fixtureCategory("stock");
        int productId = fixtureProduct(categoryId, "stock product");
        String update = "{\"name\":\"Stock edit\",\"categoryId\":%s,\"price\":3.50,\"stock\":125}"
                .formatted(categoryId);
        mvc.perform(put("/products/{id}", productId).header("Authorization", admin)
                        .contentType(APPLICATION_JSON).content(update))
                .andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(125));
        mvc.perform(put("/products/{id}", productId).header("Authorization", admin)
                        .contentType(APPLICATION_JSON).content(update.replace(",\"stock\":125", "")))
                .andExpect(status().isOk());
        mvc.perform(get("/products/{id}", productId))
                .andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(125));
    }

    @Test
    void rejectedOrderLineRollsBackOrderAndPreservesCart()
    {
        int userId = userId(fixtureUser("rollback-owner", "ROLE_USER"));
        int productId = fixtureProduct(fixtureCategory("rollback"), "rollback product");
        carts.addProduct(userId, productId);
        db.execute("alter table order_line_items add constraint audit_reject_line check (product_id <> " + productId + ")");
        try
        {
            assertThatThrownBy(() -> orders.createOrder(userId)).isInstanceOf(DataIntegrityViolationException.class);
            assertThat(count("select count(*) from orders where user_id = ?", userId)).isZero();
            assertThat(count("select count(*) from order_line_items where product_id = ?", productId)).isZero();
            assertThat(carts.getByUserId(userId).getItems()).containsKey(productId);
        }
        finally
        {
            db.execute("alter table order_line_items drop constraint audit_reject_line");
        }
    }

    @Test
    void removingCartProductPreservesOtherItemsAndRecalculatesTotal() throws Exception
    {
        String owner = fixtureUser("remove-cart-owner", "ROLE_USER");
        int ownerId = userId(owner);
        int categoryId = fixtureCategory("cart removal");
        int removedProductId = fixtureProduct(categoryId, "remove from cart");
        int retainedProductId = fixtureProduct(categoryId, "retain in cart");
        carts.addProduct(ownerId, removedProductId);
        carts.addProduct(ownerId, removedProductId);
        carts.addProduct(ownerId, retainedProductId);
        carts.addProduct(ownerId, retainedProductId);
        assertThat(carts.getByUserId(ownerId).getTotal()).isEqualByComparingTo("13.00");

        mvc.perform(delete("/cart/products/{id}", removedProductId).header("Authorization", login(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items['" + removedProductId + "']").doesNotExist())
                .andExpect(jsonPath("$.items['" + retainedProductId + "'].quantity").value(2))
                .andExpect(jsonPath("$.total").value(6.50));

        assertThat(carts.getByUserId(ownerId).getItems()).containsOnlyKeys(retainedProductId);
        mvc.perform(get("/products/{id}", removedProductId)).andExpect(status().isOk());
    }

    @Test
    void removingCartProductDoesNotRemoveSameProductFromAnotherAccount() throws Exception
    {
        String owner = fixtureUser("remove-shared-owner", "ROLE_USER");
        String other = fixtureUser("remove-shared-other", "ROLE_USER");
        int productId = fixtureProduct(fixtureCategory("shared removal"), "shared cart product");
        carts.addProduct(userId(owner), productId);
        carts.addProduct(userId(other), productId);

        mvc.perform(delete("/cart/products/{id}", productId).header("Authorization", login(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/cart").header("Authorization", login(other)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items['" + productId + "'].quantity").value(1))
                .andExpect(jsonPath("$.total").value(3.25));
    }

    @Test
    void removingAbsentCartProductIsSafeToRepeat() throws Exception
    {
        String owner = fixtureUser("repeat-cart-removal", "ROLE_USER");
        int categoryId = fixtureCategory("repeated removal");
        int absentProductId = fixtureProduct(categoryId, "absent cart product");
        int retainedProductId = fixtureProduct(categoryId, "kept cart product");
        carts.addProduct(userId(owner), retainedProductId);
        String bearer = login(owner);

        for (int attempt = 0; attempt < 2; attempt++)
        {
            mvc.perform(delete("/cart/products/{id}", absentProductId).header("Authorization", bearer))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items['" + retainedProductId + "'].quantity").value(1))
                    .andExpect(jsonPath("$.total").value(3.25));
        }
    }

    @Test
    void cartProductRemovalRequiresAuthentication() throws Exception
    {
        String owner = fixtureUser("unauthenticated-cart-removal", "ROLE_USER");
        int ownerId = userId(owner);
        int productId = fixtureProduct(fixtureCategory("protected removal"), "protected cart product");
        carts.addProduct(ownerId, productId);

        mvc.perform(delete("/cart/products/{id}", productId)).andExpect(status().isUnauthorized());

        assertThat(carts.getByUserId(ownerId).getItems()).containsOnlyKeys(productId);
    }

    @Test
    void publishedOpenApiAndSwaggerUiAreReachable() throws Exception
    {
        String specification = mvc.perform(get("/openapi.yaml")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Map<?, ?> document = new Yaml().load(specification);
        assertThat(((Map<?, ?>) document.get("paths")).keySet().stream().map(Object::toString))
                .contains("/cart", "/profile", "/orders", "/orders/{orderId}");
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    private String login(String username) throws Exception
    {
        return mvc.perform(post("/login").contentType(APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.password").doesNotExist())
                .andReturn().getResponse().getHeader("Authorization");
    }

    private String registration(String username, String role, String confirmation)
    {
        return """
                {"username":"%s","role":"%s","password":"%s","confirmPassword":"%s"}
                """.formatted(username, role, PASSWORD, confirmation);
    }

    private String fixtureUser(String username, String role)
    {
        db.update("insert into users (username, hashed_password, role) values (?, ?, ?)",
                username, passwordEncoder.encode(PASSWORD), role);
        db.update("""
                insert into profiles (user_id, first_name, last_name, phone, email, address, city, state, zip)
                values (?, 'Test', 'Shopper', '', '', '1 Test Street', 'Test City', 'WA', '98101')
                """, userId(username));
        return username;
    }

    private int userId(String username)
    {
        return db.queryForObject("select user_id from users where username = ?", Integer.class, username);
    }

    private int fixtureCategory(String name)
    {
        db.update("insert into categories (name) values (?)", name);
        return db.queryForObject("select category_id from categories where name = ?", Integer.class, name);
    }

    private int fixtureProduct(int categoryId, String name)
    {
        db.update("insert into products (name, category_id, price) values (?, ?, 3.25)", name, categoryId);
        return db.queryForObject("select product_id from products where name = ?", Integer.class, name);
    }

    private int count(String query, Object... arguments)
    {
        return db.queryForObject(query, Integer.class, arguments);
    }
}
