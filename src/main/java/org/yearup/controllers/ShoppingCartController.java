package org.yearup.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.models.ShoppingCart;
import org.yearup.models.User;
import org.yearup.security.SecurityUtils;
import org.yearup.service.ShoppingCartService;
import org.yearup.service.UserService;

import java.security.Principal;
import java.math.BigDecimal;

@RestController
@RequestMapping("/cart")
@CrossOrigin
@PreAuthorize("isAuthenticated()")
public class ShoppingCartController
{
    private final ShoppingCartService shoppingCartService;
    private final UserService userService;

    public ShoppingCartController(
            ShoppingCartService shoppingCartService,
            UserService userService)
    {
        this.shoppingCartService = shoppingCartService;
        this.userService = userService;
    }

    // ==================== GET ====================

    // Retrieve the current user's shopping cart
    @GetMapping
    public ShoppingCart getCart(Principal principal)
    {
        int userId = getUserId(principal);

        return shoppingCartService.getByUserId(userId);
    }

    // ==================== POST ====================

    // Add a product or increment its existing quantity
    @PostMapping("/products/{productId}")
    public ResponseEntity<ShoppingCart> addProduct(
            Principal principal,
            @PathVariable int productId)
    {
        int userId = getUserId(principal);

        ShoppingCart cart = shoppingCartService.addProduct(
                userId, productId);

        return ResponseEntity.status(HttpStatus.CREATED).body(cart);
    }

    // ==================== PUT ====================

    // Update the quantity of an existing cart item
    @PutMapping("/products/{productId}")
    public ShoppingCart updateProduct(
            Principal principal,
            @PathVariable int productId,
            @Valid @RequestBody QuantityRequest item)
    {
        int userId = getUserId(principal);

        int quantity;
        try
        {
            quantity = item.quantity().intValueExact();
        }
        catch (ArithmeticException e)
        {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be a whole number within range");
        }
        return shoppingCartService.updateProduct(userId, productId, quantity);
    }

    // ==================== DELETE ====================

    @DeleteMapping("/products/{productId}")
    public ShoppingCart removeProduct(Principal principal, @PathVariable int productId)
    {
        return shoppingCartService.removeProduct(getUserId(principal), productId);
    }

    // Clear the current user's shopping cart
    @DeleteMapping
    public ShoppingCart clearCart(Principal principal)
    {
        int userId = getUserId(principal);

        return shoppingCartService.clearCart(userId);
    }

    public record QuantityRequest(@NotNull BigDecimal quantity) {}

    // ==================== HELPER METHODS ====================

    // Retrieve the database ID of the authenticated user
    private int getUserId(Principal principal)
    {
        String userName = principal.getName();
        User user = userService.getByUserName(userName);

        return SecurityUtils.requireUserId(user);
    }
}
