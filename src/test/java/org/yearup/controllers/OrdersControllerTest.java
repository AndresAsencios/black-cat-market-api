package org.yearup.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import org.yearup.models.Order;
import org.yearup.models.OrderDetails;
import org.yearup.models.OrderLineItem;
import org.yearup.models.User;
import org.yearup.security.WebSecurityConfig;
import org.yearup.security.JwtAuthenticationEntryPoint;
import org.yearup.security.JwtAccessDeniedHandler;
import org.yearup.security.jwt.TokenProvider;
import org.yearup.service.OrderService;
import org.yearup.service.UserService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrdersController.class)
@Import({
        WebSecurityConfig.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class
})
public class OrdersControllerTest
{
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private TokenProvider tokenProvider;

    // ==================== CHECKOUT TESTS ====================

    // An authenticated user can successfully create an order
    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void createOrder_asUser_shouldReturnCreated() throws Exception
    {
        // Arrange
        mockAuthenticatedUser("testuser", 4);

        Order order = createTestOrder();

        when(orderService.createOrder(4))
                .thenReturn(order);

        // Act & Assert
        mockMvc.perform(post("/orders"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").value(1))
                .andExpect(jsonPath("$.userId").value(4))
                .andExpect(jsonPath("$.date").exists())
                .andExpect(jsonPath("$.address")
                        .value("123 Test Street"))
                .andExpect(jsonPath("$.city").value("Test City"))
                .andExpect(jsonPath("$.state").value("TX"))
                .andExpect(jsonPath("$.zip").value("12345"))
                .andExpect(jsonPath("$.shippingAmount").value(0));

        verify(orderService).createOrder(4);
    }

    // Unauthenticated users cannot create orders
    @Test
    void createOrder_withoutAuth_shouldReturnUnauthorized()
            throws Exception
    {
        // Act & Assert
        mockMvc.perform(post("/orders"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(orderService, userService);
    }

    // Checkout with an empty cart returns 400 Bad Request
    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void createOrder_whenCartEmpty_shouldReturnBadRequest()
            throws Exception
    {
        // Arrange
        mockAuthenticatedUser("testuser", 4);

        when(orderService.createOrder(4))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Shopping cart is empty"));

        // Act & Assert
        mockMvc.perform(post("/orders"))
                .andExpect(status().isBadRequest());

        verify(orderService).createOrder(4);
    }

    // ==================== ORDER HISTORY TESTS ====================

    // Authenticated users can retrieve their own order history
    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void getOrders_asUser_shouldReturnOwnOrders() throws Exception
    {
        // Arrange
        mockAuthenticatedUser("testuser", 4);

        when(orderService.getByUserId(4))
                .thenReturn(List.of(createTestOrder()));

        // Act & Assert
        mockMvc.perform(get("/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].orderId").value(1))
                .andExpect(jsonPath("$[0].userId").value(4));

        verify(orderService).getByUserId(4);
    }

    // An administrator with no orders receives an empty list
    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void getOrders_asAdmin_shouldReturnOwnOrderHistory()
            throws Exception
    {
        // Arrange
        mockAuthenticatedUser("admin", 2);

        when(orderService.getByUserId(2))
                .thenReturn(List.of());

        // Act & Assert
        mockMvc.perform(get("/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        verify(orderService).getByUserId(2);
    }

    // Unauthenticated users cannot access order history
    @Test
    void getOrders_withoutAuth_shouldReturnUnauthorized()
            throws Exception
    {
        // Act & Assert
        mockMvc.perform(get("/orders"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(orderService, userService);
    }

    // ==================== ORDER DETAILS TESTS ====================

    // Users can retrieve order details and purchased line items
    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void getOrderDetails_asOwner_shouldReturnOrderDetails()
            throws Exception
    {
        // Arrange
        mockAuthenticatedUser("testuser", 4);

        Order order = createTestOrder();

        OrderLineItem firstItem = new OrderLineItem();
        firstItem.setOrderLineItemId(1);
        firstItem.setOrderId(1);
        firstItem.setProductId(1);
        firstItem.setSalesPrice(new BigDecimal("99.99"));
        firstItem.setQuantity(1);

        OrderLineItem secondItem = new OrderLineItem();
        secondItem.setOrderLineItemId(2);
        secondItem.setOrderId(1);
        secondItem.setProductId(5);
        secondItem.setSalesPrice(new BigDecimal("2.79"));
        secondItem.setQuantity(1);

        OrderDetails details = new OrderDetails(
                order,
                List.of(firstItem, secondItem),
                new BigDecimal("102.78"));

        when(orderService.getOrderDetails(4, 1))
                .thenReturn(details);

        // Act & Assert
        mockMvc.perform(get("/orders/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.orderId").value(1))
                .andExpect(jsonPath("$.order.userId").value(4))
                .andExpect(jsonPath("$.lineItems.length()").value(2))
                .andExpect(jsonPath("$.lineItems[0].productId").value(1))
                .andExpect(jsonPath("$.lineItems[1].productId").value(5))
                .andExpect(jsonPath("$.total").value(102.78));

        verify(orderService).getOrderDetails(4, 1);
    }

    // Unauthenticated users cannot retrieve individual orders
    @Test
    void getOrderDetails_withoutAuth_shouldReturnUnauthorized()
            throws Exception
    {
        // Act & Assert
        mockMvc.perform(get("/orders/1"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(orderService, userService);
    }

    // Administrators cannot retrieve another user's order
    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void getOrderDetails_whenNotOwned_shouldReturnNotFound()
            throws Exception
    {
        // Arrange
        mockAuthenticatedUser("admin", 2);

        when(orderService.getOrderDetails(2, 1))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"));

        // Act & Assert
        mockMvc.perform(get("/orders/1"))
                .andExpect(status().isNotFound());

        verify(orderService).getOrderDetails(2, 1);
    }

    // A nonexistent order returns 404 Not Found
    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void getOrderDetails_whenNotFound_shouldReturn404()
            throws Exception
    {
        // Arrange
        mockAuthenticatedUser("testuser", 4);

        when(orderService.getOrderDetails(4, 999999))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"));

        // Act & Assert
        mockMvc.perform(get("/orders/999999"))
                .andExpect(status().isNotFound());

        verify(orderService).getOrderDetails(4, 999999);
    }

    // ==================== HELPER METHODS ====================

    // Mock the authenticated user's database identity
    private void mockAuthenticatedUser(String username, int userId)
    {
        User user = mock(User.class);

        when(user.getId()).thenReturn(userId);

        when(userService.getByUserName(username))
                .thenReturn(user);
    }

    // Create a reusable test order
    private Order createTestOrder()
    {
        Order order = new Order();

        order.setOrderId(1);
        order.setUserId(4);
        order.setDate(LocalDateTime.of(2026, 12, 29, 17, 35));
        order.setAddress("123 Test Street");
        order.setCity("Test City");
        order.setState("TX");
        order.setZip("12345");
        order.setShippingAmount(BigDecimal.ZERO);

        return order;
    }
}