package org.yearup.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.models.CartItem;
import org.yearup.models.Product;
import org.yearup.models.ShoppingCart;
import org.yearup.models.ShoppingCartItem;
import org.yearup.repository.ShoppingCartRepository;

import java.util.List;

@Service
public class ShoppingCartService
{
    private final ShoppingCartRepository shoppingCartRepository;
    private final ProductService productService;

    public ShoppingCartService(
            ShoppingCartRepository shoppingCartRepository,
            ProductService productService)
    {
        this.shoppingCartRepository = shoppingCartRepository;
        this.productService = productService;
    }

    // ==================== GET ====================

    // Retrieve all cart items belonging to the current user
    public ShoppingCart getByUserId(int userId)
    {
        ShoppingCart cart = new ShoppingCart();

        List<CartItem> cartItems =
                shoppingCartRepository.findByUserId(userId);

        for (CartItem cartItem : cartItems)
        {
            Product product = getProductOrThrow(cartItem.getProductId());

            ShoppingCartItem item = new ShoppingCartItem();
            item.setProduct(product);
            item.setQuantity(cartItem.getQuantity());

            cart.add(item);
        }

        return cart;
    }

    // ==================== POST ====================

    // Add a new product or increase its existing quantity
    @Transactional
    public ShoppingCart addProduct(int userId, int productId)
    {
        // Verify that the product exists
        getProductOrThrow(productId);

        CartItem existing =
                shoppingCartRepository.findByUserIdAndProductId(
                        userId, productId);

        if (existing == null)
        {
            // Create a new shopping cart record
            CartItem item = new CartItem();
            item.setUserId(userId);
            item.setProductId(productId);
            item.setQuantity(1);

            shoppingCartRepository.save(item);
        }
        else
        {
            if (existing.getQuantity() == Integer.MAX_VALUE)
            {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cart quantity is too large");
            }
            existing.setQuantity(existing.getQuantity() + 1);

            shoppingCartRepository.save(existing);
        }

        return getByUserId(userId);
    }

    // ==================== PUT ====================

    // Update the quantity of an existing cart item
    @Transactional
    public ShoppingCart updateProduct(
            int userId, int productId, int quantity)
    {
        // Validate the requested quantity
        if (quantity <= 0)
        {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Quantity must be greater than zero");
        }

        CartItem existing =
                shoppingCartRepository.findByUserIdAndProductId(
                        userId, productId);

        if (existing == null)
        {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Product not found in shopping cart");
        }

        // Replace the existing quantity
        existing.setQuantity(quantity);

        shoppingCartRepository.save(existing);

        return getByUserId(userId);
    }

    // ==================== DELETE ====================

    @Transactional
    public ShoppingCart removeProduct(int userId, int productId)
    {
        shoppingCartRepository.deleteByUserIdAndProductId(userId, productId);
        return getByUserId(userId);
    }

    // Clear all cart items belonging to the current user
    @Transactional
    public ShoppingCart clearCart(int userId)
    {
        shoppingCartRepository.deleteByUserId(userId);

        return new ShoppingCart();
    }

    // ==================== HELPER METHODS ====================

    // Retrieve product details or throw a 404 exception
    private Product getProductOrThrow(int productId)
    {
        Product product = productService.getById(productId);

        if (product == null)
        {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Product not found");
        }

        return product;
    }
}
