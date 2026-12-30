package org.yearup.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.InOrder;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.models.*;
import org.yearup.repository.OrderRepository;
import org.yearup.repository.OrderLineItemRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class OrderServiceTest
{
    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderLineItemRepository orderLineItemRepository;

    @Mock
    private ShoppingCartService shoppingCartService;

    @Mock
    private ProfileService profileService;

    @InjectMocks
    private OrderService orderService;

    // ==================== CHECKOUT TESTS ====================

    // Checkout creates an order and saves its line items
    @Test
    void createOrder_shouldSaveOrderAndLineItems()
    {
        // Arrange
        ShoppingCart cart = createTestCart();
        Profile profile = createTestProfile();

        when(shoppingCartService.getByUserId(4))
                .thenReturn(cart);

        when(profileService.getByUserId(4))
                .thenReturn(profile);

        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> {
                    Order order = invocation.getArgument(0);
                    order.setOrderId(1);
                    return order;
                });

        // Act
        Order result = orderService.createOrder(4);

        // Assert
        assertEquals(1, result.getOrderId());
        assertEquals(4, result.getUserId());
        assertNotNull(result.getDate());
        assertEquals("123 Test Street", result.getAddress());
        assertEquals("Test City", result.getCity());
        assertEquals("TX", result.getState());
        assertEquals("12345", result.getZip());
        assertEquals(BigDecimal.ZERO, result.getShippingAmount());

        ArgumentCaptor<OrderLineItem> captor =
                ArgumentCaptor.forClass(OrderLineItem.class);

        verify(orderLineItemRepository, times(2))
                .save(captor.capture());

        List<OrderLineItem> items = captor.getAllValues();

        assertEquals(2, items.size());

        OrderLineItem firstProduct = items.stream()
                .filter(item -> item.getProductId() == 1)
                .findFirst()
                .orElseThrow();

        assertEquals(1, firstProduct.getOrderId());
        assertEquals(1, firstProduct.getQuantity());
        assertEquals(new BigDecimal("99.99"),
                firstProduct.getSalesPrice());

        OrderLineItem secondProduct = items.stream()
                .filter(item -> item.getProductId() == 5)
                .findFirst()
                .orElseThrow();

        assertEquals(1, secondProduct.getOrderId());
        assertEquals(1, secondProduct.getQuantity());
        assertEquals(new BigDecimal("2.79"),
                secondProduct.getSalesPrice());

        // Verify that the cart is cleared after saving the order
        InOrder sequence = inOrder(
                orderRepository,
                orderLineItemRepository,
                shoppingCartService);

        sequence.verify(orderRepository).save(any(Order.class));

        sequence.verify(orderLineItemRepository, times(2))
                .save(any(OrderLineItem.class));

        sequence.verify(shoppingCartService).clearCart(4);
    }

    // Checkout with an empty cart returns 400 Bad Request
    @Test
    void createOrder_whenCartEmpty_shouldThrowException()
    {
        // Arrange
        when(shoppingCartService.getByUserId(4))
                .thenReturn(new ShoppingCart());

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.createOrder(4));

        // Assert
        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());

        verifyNoInteractions(orderRepository,
                orderLineItemRepository, profileService);

        verify(shoppingCartService, never()).clearCart(4);
    }

    // Checkout fails when the user's shipping profile is missing
    @Test
    void createOrder_whenProfileMissing_shouldThrowException()
    {
        // Arrange
        when(shoppingCartService.getByUserId(4))
                .thenReturn(createTestCart());

        when(profileService.getByUserId(4))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Profile not found"));

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.createOrder(4));

        // Assert
        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        verifyNoInteractions(orderRepository,
                orderLineItemRepository);

        verify(shoppingCartService, never()).clearCart(4);
    }

    // A failed line item save must not clear the shopping cart
    @Test
    void createOrder_whenLineItemSaveFails_shouldNotClearCart()
    {
        // Arrange
        when(shoppingCartService.getByUserId(4))
                .thenReturn(createTestCart());

        when(profileService.getByUserId(4))
                .thenReturn(createTestProfile());

        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> {
                    Order order = invocation.getArgument(0);
                    order.setOrderId(1);
                    return order;
                });

        when(orderLineItemRepository.save(any(OrderLineItem.class)))
                .thenThrow(new RuntimeException("Database error"));

        // Act & Assert
        assertThrows(RuntimeException.class,
                () -> orderService.createOrder(4));

        verify(shoppingCartService, never()).clearCart(4);
    }

    // ==================== ORDER HISTORY TESTS ====================

    // Retrieve all orders belonging to a specific user
    @Test
    void getByUserId_shouldReturnUserOrders()
    {
        // Arrange
        Order order = new Order();
        order.setOrderId(1);
        order.setUserId(4);

        when(orderRepository.findByUserId(4))
                .thenReturn(List.of(order));

        // Act
        List<Order> result = orderService.getByUserId(4);

        // Assert
        assertEquals(1, result.size());
        assertEquals(4, result.get(0).getUserId());
        assertEquals(1, result.get(0).getOrderId());

        verify(orderRepository).findByUserId(4);
    }

    // A user with no previous orders receives an empty list
    @Test
    void getByUserId_whenNoOrders_shouldReturnEmptyList()
    {
        // Arrange
        when(orderRepository.findByUserId(2))
                .thenReturn(List.of());

        // Act
        List<Order> result = orderService.getByUserId(2);

        // Assert
        assertTrue(result.isEmpty());

        verify(orderRepository).findByUserId(2);
    }

    // Retrieve order details and calculate the historical total
    @Test
    void getOrderDetails_shouldReturnOrderItemsAndTotal()
    {
        // Arrange
        Order order = new Order();
        order.setOrderId(1);
        order.setUserId(4);
        order.setShippingAmount(new BigDecimal("5.00"));

        OrderLineItem item = new OrderLineItem();
        item.setOrderId(1);
        item.setProductId(1);
        item.setSalesPrice(new BigDecimal("10.00"));
        item.setQuantity(2);
        item.setDiscount(new BigDecimal("2.00"));

        when(orderRepository.findByOrderIdAndUserId(1, 4))
                .thenReturn(Optional.of(order));

        when(orderLineItemRepository.findByOrderId(1))
                .thenReturn(List.of(item));

        // Act
        OrderDetails result = orderService.getOrderDetails(4, 1);

        // Assert
        assertEquals(1, result.order().getOrderId());
        assertEquals(4, result.order().getUserId());
        assertEquals(1, result.lineItems().size());
        assertEquals(new BigDecimal("23.00"), result.total());

        verify(orderRepository).findByOrderIdAndUserId(1, 4);
        verify(orderLineItemRepository).findByOrderId(1);
    }

    // Users cannot retrieve orders belonging to another account
    @Test
    void getOrderDetails_whenNotOwned_shouldThrowException()
    {
        // Arrange
        when(orderRepository.findByOrderIdAndUserId(1, 2))
                .thenReturn(Optional.empty());

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.getOrderDetails(2, 1));

        // Assert
        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        verify(orderRepository).findByOrderIdAndUserId(1, 2);

        verifyNoInteractions(orderLineItemRepository);
    }

    // ==================== HELPER METHODS ====================

    // Build a reusable shopping cart for checkout tests
    private ShoppingCart createTestCart()
    {
        Product firstProduct = new Product();
        firstProduct.setProductId(1);
        firstProduct.setPrice(new BigDecimal("99.99"));

        Product secondProduct = new Product();
        secondProduct.setProductId(5);
        secondProduct.setPrice(new BigDecimal("2.79"));

        ShoppingCartItem firstItem = new ShoppingCartItem();
        firstItem.setProduct(firstProduct);
        firstItem.setQuantity(1);

        ShoppingCartItem secondItem = new ShoppingCartItem();
        secondItem.setProduct(secondProduct);
        secondItem.setQuantity(1);

        ShoppingCart cart = new ShoppingCart();
        cart.add(firstItem);
        cart.add(secondItem);

        return cart;
    }

    // Build a reusable shipping profile for checkout tests
    private Profile createTestProfile()
    {
        Profile profile = new Profile();

        profile.setUserId(4);
        profile.setAddress("123 Test Street");
        profile.setCity("Test City");
        profile.setState("TX");
        profile.setZip("12345");

        return profile;
    }
}