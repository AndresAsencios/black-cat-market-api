package org.yearup.controllers;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.yearup.models.Order;
import org.yearup.models.User;
import org.yearup.security.SecurityUtils;
import org.yearup.service.OrderService;
import org.yearup.service.UserService;
import org.yearup.models.OrderDetails;
import java.util.List;

import java.security.Principal;

@RestController
@RequestMapping("/orders")
@CrossOrigin
@PreAuthorize("isAuthenticated()")
public class OrdersController
{
    private final OrderService orderService;
    private final UserService userService;

    // Constructor injection
    public OrdersController(
            OrderService orderService,
            UserService userService)
    {
        this.orderService = orderService;
        this.userService = userService;
    }
    // ==================== GET ====================

    // Retrieve the authenticated user's order history
    @GetMapping
    public List<Order> getOrders(Principal principal)
    {
        int userId = getUserId(principal);

        return orderService.getByUserId(userId);
    }

    // Retrieve a specific order belonging to the authenticated user
    @GetMapping("/{orderId}")
    public OrderDetails getOrderById(
            Principal principal,
            @PathVariable("orderId") int orderId)
    {
        int userId = getUserId(principal);

        return orderService.getOrderDetails(userId, orderId);
    }

    // ==================== POST ====================

    // Create an order from the authenticated user's shopping cart
    @PostMapping
    public ResponseEntity<Order> createOrder(Principal principal)
    {
        // Retrieve the authenticated user's database ID
        int userId = getUserId(principal);

        // Create the order
        Order order = orderService.createOrder(userId);

        // Return the newly created order with HTTP 201
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(order);
    }

    // ==================== HELPER METHODS ====================

    // Retrieve the database ID of the authenticated user
    private int getUserId(Principal principal)
    {
        String userName = principal.getName();

        User user = userService.getByUserName(userName);

        return SecurityUtils.requireUserId(user);
    }
}
