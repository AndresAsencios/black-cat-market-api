package org.yearup.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.models.Order;
import org.yearup.models.OrderLineItem;
import org.yearup.models.Profile;
import org.yearup.models.ShoppingCart;
import org.yearup.models.ShoppingCartItem;
import org.yearup.repository.OrderRepository;
import org.yearup.repository.OrderLineItemRepository;
import org.yearup.models.OrderDetails;
import java.util.List;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
public class OrderService
{
    private final OrderRepository orderRepository;
    private final OrderLineItemRepository orderLineItemRepository;
    private final ShoppingCartService shoppingCartService;
    private final ProfileService profileService;

    // Constructor injection
    public OrderService(
            OrderRepository orderRepository,
            OrderLineItemRepository orderLineItemRepository,
            ShoppingCartService shoppingCartService,
            ProfileService profileService)
    {
        this.orderRepository = orderRepository;
        this.orderLineItemRepository = orderLineItemRepository;
        this.shoppingCartService = shoppingCartService;
        this.profileService = profileService;
    }

    // ==================== POST ====================

    // Create an order from the authenticated user's shopping cart
    @Transactional
    public Order createOrder(int userId)
    {
        // Retrieve the user's shopping cart
        ShoppingCart cart =
                shoppingCartService.getByUserId(userId);

        // Prevent checkout when the shopping cart is empty
        if (cart.getItems().isEmpty())
        {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Shopping cart is empty");
        }

        // Retrieve the user's shipping information
        Profile profile = profileService.getByUserId(userId);
        if (!StringUtils.hasText(profile.getAddress()) || profile.getAddress().length() > 100
                || !StringUtils.hasText(profile.getCity()) || !StringUtils.hasText(profile.getState())
                || !StringUtils.hasText(profile.getZip()))
        {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A complete shipping address is required");
        }

        // Create the order
        Order order = new Order();

        order.setUserId(userId);
        order.setDate(LocalDateTime.now());
        order.setAddress(profile.getAddress());
        order.setCity(profile.getCity());
        order.setState(profile.getState());
        order.setZip(profile.getZip());
        order.setShippingAmount(BigDecimal.ZERO);

        // Save the order and retrieve its generated ID
        Order savedOrder = orderRepository.save(order);

        // Convert each shopping cart item into an order line item
        for (ShoppingCartItem cartItem : cart.getItems().values())
        {
            OrderLineItem lineItem = new OrderLineItem();

            lineItem.setOrderId(savedOrder.getOrderId());
            lineItem.setProductId(cartItem.getProductId());
            lineItem.setSalesPrice(cartItem.getProduct().getPrice());
            lineItem.setQuantity(cartItem.getQuantity());

            // Store the monetary discount for the entire line item
            BigDecimal subtotal = cartItem.getProduct().getPrice()
                    .multiply(BigDecimal.valueOf(cartItem.getQuantity()));

            lineItem.setDiscount(
                    subtotal.subtract(cartItem.getLineTotal()));

            // Save the order line item
            orderLineItemRepository.save(lineItem);
        }

        // Clear the shopping cart after creating the order
        shoppingCartService.clearCart(userId);

        // Return the newly created order
        return savedOrder;
    }
    // ==================== GET ====================

    // Retrieve all orders belonging to the authenticated user
    @Transactional(readOnly = true)
    public List<Order> getByUserId(int userId)
    {
        return orderRepository.findByUserId(userId);
    }

    // Retrieve a specific order and its associated line items
    @Transactional(readOnly = true)
    public OrderDetails getOrderDetails(int userId, int orderId)
    {
        // Verify that the order belongs to the authenticated user
        Order order = orderRepository
                .findByOrderIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"));

        // Retrieve previously purchased products
        List<OrderLineItem> lineItems =
                orderLineItemRepository.findByOrderId(orderId);

        // Calculate the total using stored purchase prices
        BigDecimal total = lineItems.stream()
                .map(item -> item.getSalesPrice()
                        .multiply(BigDecimal.valueOf(item.getQuantity()))
                        .subtract(item.getDiscount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Include the original shipping charge
        total = total.add(order.getShippingAmount());

        return new OrderDetails(order, lineItems, total);
    }
}
