package org.yearup.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.models.Product;
import org.yearup.models.ShoppingCart;
import org.yearup.models.ShoppingCartItem;
import org.yearup.models.User;
import org.yearup.security.WebSecurityConfig;
import org.yearup.security.JwtAuthenticationEntryPoint;
import org.yearup.security.JwtAccessDeniedHandler;
import org.yearup.security.jwt.TokenProvider;
import org.yearup.service.ShoppingCartService;
import org.yearup.service.UserService;

import java.math.BigDecimal;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ShoppingCartController.class)
@Import({
        WebSecurityConfig.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class
})
public class ShoppingCartControllerTest
{
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ShoppingCartService shoppingCartService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private TokenProvider tokenProvider;

    // ==================== AUTHENTICATION TESTS ====================

    // Unauthenticated users cannot retrieve a cart
    @Test
    void getCart_withoutAuthentication_shouldReturnUnauthorized()
            throws Exception
    {
        mockMvc.perform(get("/cart"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(shoppingCartService, userService);
    }

    // Unauthenticated users cannot add products
    @Test
    void addProduct_withoutAuthentication_shouldReturnUnauthorized()
            throws Exception
    {
        mockMvc.perform(post("/cart/products/1"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(shoppingCartService, userService);
    }

    // Unauthenticated users cannot update quantities
    @Test
    void updateProduct_withoutAuthentication_shouldReturnUnauthorized()
            throws Exception
    {
        mockMvc.perform(put("/cart/products/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "quantity": 5
                            }
                            """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(shoppingCartService, userService);
    }

    // Unauthenticated users cannot clear a cart
    @Test
    void clearCart_withoutAuthentication_shouldReturnUnauthorized()
            throws Exception
    {
        mockMvc.perform(delete("/cart"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(shoppingCartService, userService);
    }

    // ==================== GET TESTS ====================

    // Authenticated users can retrieve their own cart
    @Test
    @WithMockUser(username = "user", roles = "USER")
    void getCart_asUser_shouldReturnUserCart() throws Exception
    {
        // Arrange
        mockAuthenticatedUser("user", 2);

        when(shoppingCartService.getByUserId(2))
                .thenReturn(createCart(2));

        // Act & Assert
        mockMvc.perform(get("/cart"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items['1'].quantity").value(2))
                .andExpect(jsonPath("$.total").value(5.98));

        verify(userService).getByUserName("user");
        verify(shoppingCartService).getByUserId(2);
    }

    // Administrators retrieve their own separate cart
    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void getCart_asAdmin_shouldReturnAdminCart() throws Exception
    {
        // Arrange
        mockAuthenticatedUser("admin", 1);

        when(shoppingCartService.getByUserId(1))
                .thenReturn(new ShoppingCart());

        // Act & Assert
        mockMvc.perform(get("/cart"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.total").value(0));

        verify(userService).getByUserName("admin");
        verify(shoppingCartService).getByUserId(1);
        verify(shoppingCartService, never()).getByUserId(2);
    }

    // ==================== POST TESTS ====================

    // Authenticated users can add a product to their cart
    @Test
    @WithMockUser(username = "user", roles = "USER")
    void addProduct_shouldReturnCreatedCart() throws Exception
    {
        // Arrange
        mockAuthenticatedUser("user", 2);

        when(shoppingCartService.addProduct(2, 1))
                .thenReturn(createCart(1));

        // Act & Assert
        mockMvc.perform(post("/cart/products/1"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items['1'].quantity").value(1))
                .andExpect(jsonPath("$.total").value(2.99));

        verify(shoppingCartService).addProduct(2, 1);
    }

    // ==================== PUT TESTS ====================

    // Authenticated users can update cart quantities
    @Test
    @WithMockUser(username = "user", roles = "USER")
    void updateProduct_shouldReturnUpdatedCart() throws Exception
    {
        // Arrange
        mockAuthenticatedUser("user", 2);

        when(shoppingCartService.updateProduct(2, 1, 5))
                .thenReturn(createCart(5));

        // Act & Assert
        mockMvc.perform(put("/cart/products/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "quantity": 5
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items['1'].quantity").value(5))
                .andExpect(jsonPath("$.total").value(14.95));

        verify(shoppingCartService).updateProduct(2, 1, 5);
    }

    // Invalid quantities return 400 Bad Request
    @Test
    @WithMockUser(username = "user", roles = "USER")
    void updateProduct_withInvalidQuantity_shouldReturnBadRequest()
            throws Exception
    {
        // Arrange
        mockAuthenticatedUser("user", 2);

        when(shoppingCartService.updateProduct(2, 1, 0))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Quantity must be greater than zero"));

        // Act & Assert
        mockMvc.perform(put("/cart/products/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "quantity": 0
                            }
                            """))
                .andExpect(status().isBadRequest());

        verify(shoppingCartService).updateProduct(2, 1, 0);
    }

    // ==================== DELETE TESTS ====================

    // Authenticated users can clear their own cart
    @Test
    @WithMockUser(username = "user", roles = "USER")
    void clearCart_shouldReturnEmptyCart() throws Exception
    {
        // Arrange
        mockAuthenticatedUser("user", 2);

        when(shoppingCartService.clearCart(2))
                .thenReturn(new ShoppingCart());

        // Act & Assert
        mockMvc.perform(delete("/cart"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.total").value(0));

        verify(shoppingCartService).clearCart(2);
    }

    // ==================== HELPER METHODS ====================

    // Mock the database lookup for an authenticated user
    private void mockAuthenticatedUser(String username, int userId)
    {
        User user = mock(User.class);

        when(user.getId()).thenReturn(userId);
        when(userService.getByUserName(username)).thenReturn(user);
    }

    // Create a sample shopping cart with a specified quantity
    private ShoppingCart createCart(int quantity)
    {
        Product product = new Product();
        product.setProductId(1);
        product.setName("Apple");
        product.setPrice(new BigDecimal("2.99"));

        ShoppingCartItem item = new ShoppingCartItem();
        item.setProduct(product);
        item.setQuantity(quantity);

        ShoppingCart cart = new ShoppingCart();
        cart.add(item);

        return cart;
    }
}