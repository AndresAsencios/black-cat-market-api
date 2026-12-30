package org.yearup.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.models.Order;
import org.yearup.models.OrderLineItem;
import org.yearup.models.Profile;
import org.yearup.models.ShoppingCart;
import org.yearup.models.ShoppingCartItem;
import org.yearup.repository.OrderRepository;
import org.yearup.repository.OrderLineItemRepository;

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
}