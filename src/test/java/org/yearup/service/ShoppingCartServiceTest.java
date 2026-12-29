package org.yearup.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.models.CartItem;
import org.yearup.models.Product;
import org.yearup.models.ShoppingCart;
import org.yearup.repository.ShoppingCartRepository;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ShoppingCartServiceTest
{
    @Mock
    private ShoppingCartRepository shoppingCartRepository;

    @Mock
    private ProductService productService;

    @InjectMocks
    private ShoppingCartService shoppingCartService;

    // ==================== GET TESTS ====================

    // Retrieve an empty shopping cart
    @Test
    void getByUserId_shouldReturnEmptyCart()
    {
        // Arrange
        when(shoppingCartRepository.findByUserId(1))
                .thenReturn(List.of());

        // Act
        ShoppingCart result = shoppingCartService.getByUserId(1);

        // Assert
        assertTrue(result.getItems().isEmpty());
        assertEquals(BigDecimal.ZERO, result.getTotal());

        verify(shoppingCartRepository).findByUserId(1);
        verifyNoInteractions(productService);
    }

    // Retrieve cart items with product details and correct totals
    @Test
    void getByUserId_shouldReturnCartWithCorrectTotal()
    {
        // Arrange
        Product apple = createProduct(1, "Apple", "2.99");
        Product banana = createProduct(2, "Banana", "1.99");

        CartItem apples = createCartItem(1, 1, 2);
        CartItem bananas = createCartItem(1, 2, 3);

        when(shoppingCartRepository.findByUserId(1))
                .thenReturn(List.of(apples, bananas));

        when(productService.getById(1)).thenReturn(apple);
        when(productService.getById(2)).thenReturn(banana);

        // Act
        ShoppingCart result = shoppingCartService.getByUserId(1);

        // Assert
        assertEquals(2, result.getItems().size());
        assertEquals("Apple", result.get(1).getProduct().getName());
        assertEquals(2, result.get(1).getQuantity());
        assertEquals(3, result.get(2).getQuantity());

        assertEquals(new BigDecimal("5.98"),
                result.get(1).getLineTotal());

        assertEquals(new BigDecimal("5.97"),
                result.get(2).getLineTotal());

        assertEquals(new BigDecimal("11.95"), result.getTotal());

        verify(shoppingCartRepository).findByUserId(1);
        verify(productService).getById(1);
        verify(productService).getById(2);
    }

    // ==================== POST TESTS ====================

    // Add a new product with quantity one
    @Test
    void addProduct_shouldCreateNewCartItem()
    {
        // Arrange
        Product apple = createProduct(1, "Apple", "2.99");
        CartItem saved = createCartItem(1, 1, 1);

        when(productService.getById(1)).thenReturn(apple);

        when(shoppingCartRepository.findByUserIdAndProductId(1, 1))
                .thenReturn(null);

        when(shoppingCartRepository.findByUserId(1))
                .thenReturn(List.of(saved));

        // Act
        ShoppingCart result =
                shoppingCartService.addProduct(1, 1);

        // Assert
        ArgumentCaptor<CartItem> captor =
                ArgumentCaptor.forClass(CartItem.class);

        verify(shoppingCartRepository).save(captor.capture());

        CartItem inserted = captor.getValue();

        assertEquals(1, inserted.getUserId());
        assertEquals(1, inserted.getProductId());
        assertEquals(1, inserted.getQuantity());

        assertEquals(1, result.get(1).getQuantity());
        assertEquals(new BigDecimal("2.99"), result.getTotal());
    }

    // Adding the same product increments its quantity
    @Test
    void addProduct_shouldIncrementExistingQuantity()
    {
        // Arrange
        Product apple = createProduct(1, "Apple", "2.99");
        CartItem existing = createCartItem(1, 1, 1);

        when(productService.getById(1)).thenReturn(apple);

        when(shoppingCartRepository.findByUserIdAndProductId(1, 1))
                .thenReturn(existing);

        when(shoppingCartRepository.findByUserId(1))
                .thenReturn(List.of(existing));

        // Act
        ShoppingCart result =
                shoppingCartService.addProduct(1, 1);

        // Assert
        assertEquals(2, existing.getQuantity());
        assertEquals(2, result.get(1).getQuantity());
        assertEquals(new BigDecimal("5.98"), result.getTotal());

        verify(shoppingCartRepository).save(existing);
    }

    // Prevent adding a product that does not exist
    @Test
    void addProduct_shouldThrowNotFoundForInvalidProduct()
    {
        // Arrange
        when(productService.getById(999)).thenReturn(null);

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> shoppingCartService.addProduct(1, 999));

        // Assert
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verifyNoInteractions(shoppingCartRepository);
    }

    // ==================== PUT TESTS ====================

    // Update the quantity of an existing cart item
    @Test
    void updateProduct_shouldReplaceQuantity()
    {
        // Arrange
        Product apple = createProduct(1, "Apple", "2.99");
        CartItem existing = createCartItem(1, 1, 2);

        when(shoppingCartRepository.findByUserIdAndProductId(1, 1))
                .thenReturn(existing);

        when(shoppingCartRepository.findByUserId(1))
                .thenReturn(List.of(existing));

        when(productService.getById(1)).thenReturn(apple);

        // Act
        ShoppingCart result =
                shoppingCartService.updateProduct(1, 1, 5);

        // Assert
        assertEquals(5, existing.getQuantity());
        assertEquals(5, result.get(1).getQuantity());
        assertEquals(new BigDecimal("14.95"), result.getTotal());

        verify(shoppingCartRepository).save(existing);
    }

    // Reject zero and negative cart quantities
    @Test
    void updateProduct_shouldRejectInvalidQuantity()
    {
        // Act
        ResponseStatusException zeroQuantity = assertThrows(
                ResponseStatusException.class,
                () -> shoppingCartService.updateProduct(1, 1, 0));

        ResponseStatusException negativeQuantity = assertThrows(
                ResponseStatusException.class,
                () -> shoppingCartService.updateProduct(1, 1, -5));

        // Assert
        assertEquals(HttpStatus.BAD_REQUEST,
                zeroQuantity.getStatusCode());

        assertEquals(HttpStatus.BAD_REQUEST,
                negativeQuantity.getStatusCode());

        verifyNoInteractions(shoppingCartRepository);
    }

    // Prevent updating a product that is not in the user's cart
    @Test
    void updateProduct_shouldThrowNotFoundForMissingCartItem()
    {
        // Arrange
        when(shoppingCartRepository.findByUserIdAndProductId(1, 999))
                .thenReturn(null);

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> shoppingCartService.updateProduct(1, 999, 5));

        // Assert
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verify(shoppingCartRepository, never())
                .save(any(CartItem.class));
    }

    // ==================== DELETE TESTS ====================

    // Clear only the specified user's shopping cart
    @Test
    void clearCart_shouldDeleteUserItemsAndReturnEmptyCart()
    {
        // Act
        ShoppingCart result = shoppingCartService.clearCart(1);

        // Assert
        assertTrue(result.getItems().isEmpty());
        assertEquals(BigDecimal.ZERO, result.getTotal());

        verify(shoppingCartRepository).deleteByUserId(1);
        verifyNoMoreInteractions(shoppingCartRepository);
    }

    // ==================== HELPER METHODS ====================

    // Create sample products for testing
    private Product createProduct(int productId, String name, String price)
    {
        Product product = new Product();
        product.setProductId(productId);
        product.setName(name);
        product.setPrice(new BigDecimal(price));

        return product;
    }

    // Create sample cart records for testing
    private CartItem createCartItem(int userId, int productId, int quantity)
    {
        CartItem item = new CartItem();
        item.setUserId(userId);
        item.setProductId(productId);
        item.setQuantity(quantity);

        return item;
    }
}
