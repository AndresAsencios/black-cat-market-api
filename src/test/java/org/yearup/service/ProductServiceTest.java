package org.yearup.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.yearup.models.Product;
import org.yearup.repository.ProductRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ProductServiceTest {
    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    @Test
    void searchWithoutFilters_shouldReturnAllProducts() {
        // Arrange
        Product product1 = new Product();
        product1.setProductId(1);
        product1.setName("Apple");
        product1.setPrice(new BigDecimal("2.99"));
        product1.setFeatured(true);

        Product product2 = new Product();
        product2.setProductId(2);
        product2.setName("Banana");
        product2.setPrice(new BigDecimal("1.99"));
        product2.setFeatured(false);

        when(productRepository.findAll())
                .thenReturn(List.of(product1, product2));

        // Act
        List<Product> result = productService.search(null, null, null, null);

        // Assert
        assertEquals(2, result.size());
        assertTrue(result.contains(product1));
        assertTrue(result.contains(product2));

        verify(productRepository, times(1)).findAll();
    }
    @Test
    void update_shouldPersistStockChanges()
    {
        // Arrange
        // Existing product from the database
        Product existing = new Product();
        existing.setProductId(1);
        existing.setName("Apple");
        existing.setStock(100);

        // Incoming updated product
        Product updated = new Product();
        updated.setName("Apple");
        updated.setStock(125);

        when(productRepository.findById(1))
                .thenReturn(Optional.of(existing));

        when(productRepository.save(existing))
                .thenReturn(existing);

        // Act
        Product result = productService.update(1, updated);

        // Assert
        assertEquals(125, result.getStock());
        assertEquals(1, result.getProductId());
        assertEquals("Apple", result.getName());

        verify(productRepository).findById(1);
        verify(productRepository).save(existing);
    }
    @Test
    void searchByCategory_shouldReturnMatchingProducts()
    {
        // Arrange
        Product apple = new Product();
        apple.setProductId(1);
        apple.setName("Apple");
        apple.setCategoryId(1);
        apple.setFeatured(true);

        Product banana = new Product();
        banana.setProductId(2);
        banana.setName("Banana");
        banana.setCategoryId(1);
        banana.setFeatured(false);

        when(productRepository.findByCategoryId(1))
                .thenReturn(List.of(apple, banana));

        // Act
        List<Product> result = productService.search(
                1, null, null, null);

        // Assert
        assertEquals(2, result.size());
        assertTrue(result.contains(apple));
        assertTrue(result.contains(banana));

        verify(productRepository).findByCategoryId(1);
        verify(productRepository, never()).findAll();
    }
    @Test
    void searchByMinPrice_shouldReturnProductsAtOrAboveMinimum()
    {
        // Arrange
        Product apple = new Product();
        apple.setProductId(1);
        apple.setPrice(new BigDecimal("2.99"));

        Product blueberries = new Product();
        blueberries.setProductId(2);
        blueberries.setPrice(new BigDecimal("5.00"));

        Product oliveOil = new Product();
        oliveOil.setProductId(3);
        oliveOil.setPrice(new BigDecimal("10.99"));

        when(productRepository.findAll())
                .thenReturn(List.of(apple, blueberries, oliveOil));

        // Act
        List<Product> result = productService.search(
                null, new BigDecimal("5.00"), null, null);

        // Assert
        assertEquals(2, result.size());
        assertFalse(result.contains(apple));
        assertTrue(result.contains(blueberries));
        assertTrue(result.contains(oliveOil));

        verify(productRepository).findAll();
    }
    @Test
    void searchByMaxPrice_shouldReturnProductsAtOrBelowMaximum()
    {
        // Arrange
        Product apple = new Product();
        apple.setProductId(1);
        apple.setPrice(new BigDecimal("2.99"));

        Product blueberries = new Product();
        blueberries.setProductId(2);
        blueberries.setPrice(new BigDecimal("5.00"));

        Product oliveOil = new Product();
        oliveOil.setProductId(3);
        oliveOil.setPrice(new BigDecimal("10.99"));

        when(productRepository.findAll())
                .thenReturn(List.of(apple, blueberries, oliveOil));

        // Act
        List<Product> result = productService.search(
                null, null, new BigDecimal("5.00"), null);

        // Assert
        assertEquals(2, result.size());
        assertTrue(result.contains(apple));
        assertTrue(result.contains(blueberries));
        assertFalse(result.contains(oliveOil));

        verify(productRepository).findAll();
    }
    @Test
    void searchByPriceRange_shouldReturnProductsWithinRange()
    {
        // Arrange
        Product apple = new Product();
        apple.setProductId(1);
        apple.setPrice(new BigDecimal("2.99"));

        Product blueberries = new Product();
        blueberries.setProductId(2);
        blueberries.setPrice(new BigDecimal("5.00"));

        Product honey = new Product();
        honey.setProductId(3);
        honey.setPrice(new BigDecimal("7.99"));

        Product coffee = new Product();
        coffee.setProductId(4);
        coffee.setPrice(new BigDecimal("10.00"));

        Product oliveOil = new Product();
        oliveOil.setProductId(5);
        oliveOil.setPrice(new BigDecimal("10.99"));

        when(productRepository.findAll())
                .thenReturn(List.of(
                        apple, blueberries, honey, coffee, oliveOil));

        // Act
        List<Product> result = productService.search(
                null,
                new BigDecimal("5.00"),
                new BigDecimal("10.00"),
                null);

        // Assert
        assertEquals(3, result.size());
        assertFalse(result.contains(apple));
        assertTrue(result.contains(blueberries));
        assertTrue(result.contains(honey));
        assertTrue(result.contains(coffee));
        assertFalse(result.contains(oliveOil));

        verify(productRepository).findAll();
    }
    @Test
    void searchBySubCategory_shouldIgnoreCase()
    {
        // Arrange
        Product apple = new Product();
        apple.setProductId(1);
        apple.setSubCategory("Fruit");
        apple.setFeatured(true);

        Product banana = new Product();
        banana.setProductId(2);
        banana.setSubCategory("fruit");
        banana.setFeatured(false);

        Product carrot = new Product();
        carrot.setProductId(3);
        carrot.setSubCategory("Vegetable");

        when(productRepository.findAll())
                .thenReturn(List.of(apple, banana, carrot));

        // Act
        List<Product> result = productService.search(
                null, null, null, "fRuIt");

        // Assert
        assertEquals(2, result.size());
        assertTrue(result.contains(apple));
        assertTrue(result.contains(banana));
        assertFalse(result.contains(carrot));

        verify(productRepository).findAll();
    }
    @Test
    void searchWithCombinedFilters_shouldReturnMatchingProducts()
    {
        // Arrange
        Product blueberries = new Product();
        blueberries.setProductId(1);
        blueberries.setCategoryId(1);
        blueberries.setPrice(new BigDecimal("5.00"));
        blueberries.setSubCategory("Fruit");
        blueberries.setFeatured(true);

        Product strawberries = new Product();
        strawberries.setProductId(2);
        strawberries.setCategoryId(1);
        strawberries.setPrice(new BigDecimal("10.00"));
        strawberries.setSubCategory("Fruit");
        strawberries.setFeatured(false);

        Product apple = new Product();
        apple.setProductId(3);
        apple.setCategoryId(1);
        apple.setPrice(new BigDecimal("2.99"));
        apple.setSubCategory("Fruit");

        Product mango = new Product();
        mango.setProductId(4);
        mango.setCategoryId(1);
        mango.setPrice(new BigDecimal("12.99"));
        mango.setSubCategory("Fruit");

        Product carrot = new Product();
        carrot.setProductId(5);
        carrot.setCategoryId(1);
        carrot.setPrice(new BigDecimal("6.99"));
        carrot.setSubCategory("Vegetable");

        when(productRepository.findByCategoryId(1))
                .thenReturn(List.of(
                        blueberries, strawberries, apple, mango, carrot));

        // Act
        List<Product> result = productService.search(
                1,
                new BigDecimal("5.00"),
                new BigDecimal("10.00"),
                "fRuIt");

        // Assert
        assertEquals(2, result.size());
        assertTrue(result.contains(blueberries));
        assertTrue(result.contains(strawberries));
        assertFalse(result.contains(apple));
        assertFalse(result.contains(mango));
        assertFalse(result.contains(carrot));

        verify(productRepository).findByCategoryId(1);
        verify(productRepository, never()).findAll();
    }
}


