package org.yearup.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.models.Category;
import org.yearup.repository.CategoryRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class CategoryServiceTest
{
    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private CategoryService categoryService;

    @Test
    void getAllCategories_shouldReturnAllCategories()
    {
        // Arrange
        Category produce = new Category();
        produce.setCategoryId(1);
        produce.setName("Fresh Produce");

        Category dairy = new Category();
        dairy.setCategoryId(2);
        dairy.setName("Dairy & Eggs");

        when(categoryRepository.findAll())
                .thenReturn(List.of(produce, dairy));

        // Act
        List<Category> result = categoryService.getAllCategories();

        // Assert
        assertEquals(2, result.size());
        assertTrue(result.contains(produce));
        assertTrue(result.contains(dairy));

        verify(categoryRepository).findAll();
    }
    @Test
    void getById_shouldReturnCorrectCategory()
    {
        // Arrange
        Category produce = new Category();
        produce.setCategoryId(1);
        produce.setName("Fresh Produce");
        produce.setDescription("Fresh fruits and vegetables");

        when(categoryRepository.findById(1))
                .thenReturn(Optional.of(produce));

        // Act
        Category result = categoryService.getById(1);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getCategoryId());
        assertEquals("Fresh Produce", result.getName());
        assertEquals("Fresh fruits and vegetables",
                result.getDescription());

        verify(categoryRepository).findById(1);
    }
    @Test
    void getById_shouldThrowNotFoundWhenCategoryDoesNotExist()
    {
        // Arrange
        int categoryId = 999;

        when(categoryRepository.findById(categoryId))
                .thenReturn(Optional.empty());

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> categoryService.getById(categoryId));

        // Assert
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertEquals("Category not found", exception.getReason());

        verify(categoryRepository).findById(categoryId);
    }
    @Test
    void create_shouldResetIdAndSaveNewCategory()
    {
        // Arrange
        Category incoming = new Category();
        incoming.setCategoryId(99);
        incoming.setName("Frozen Foods");
        incoming.setDescription("Frozen meals and vegetables");

        Category saved = new Category();
        saved.setCategoryId(4);
        saved.setName("Frozen Foods");
        saved.setDescription("Frozen meals and vegetables");

        when(categoryRepository.save(incoming))
                .thenReturn(saved);

        // Act
        Category result = categoryService.create(incoming);

        // Assert
        assertEquals(0, incoming.getCategoryId());
        assertEquals(4, result.getCategoryId());
        assertEquals("Frozen Foods", result.getName());
        assertEquals("Frozen meals and vegetables",
                result.getDescription());

        verify(categoryRepository).save(incoming);
    }
    @Test
    void update_shouldUpdateCategoryAndPreserveId()
    {
        // Arrange
        Category existing = new Category();
        existing.setCategoryId(1);
        existing.setName("Fresh Produce");
        existing.setDescription("Fresh fruits");

        Category updated = new Category();
        updated.setCategoryId(99);
        updated.setName("Organic Produce");
        updated.setDescription("Organic fruits and vegetables");

        when(categoryRepository.findById(1))
                .thenReturn(Optional.of(existing));

        when(categoryRepository.save(existing))
                .thenReturn(existing);

        // Act
        Category result = categoryService.update(1, updated);

        // Assert
        assertEquals(1, result.getCategoryId());
        assertEquals("Organic Produce", result.getName());
        assertEquals("Organic fruits and vegetables",
                result.getDescription());

        verify(categoryRepository).findById(1);
        verify(categoryRepository).save(existing);
    }
    @Test
    void update_shouldThrowNotFoundWhenCategoryDoesNotExist()
    {
        // Arrange
        int categoryId = 999;

        Category updated = new Category();
        updated.setName("Organic Produce");
        updated.setDescription("Organic fruits and vegetables");

        when(categoryRepository.findById(categoryId))
                .thenReturn(Optional.empty());

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> categoryService.update(categoryId, updated));

        // Assert
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertEquals("Category not found", exception.getReason());

        verify(categoryRepository).findById(categoryId);
        verify(categoryRepository, never()).save(any(Category.class));
    }
    @Test
    void delete_shouldDeleteExistingCategory()
    {
        // Arrange
        Category existing = new Category();
        existing.setCategoryId(1);
        existing.setName("Fresh Produce");

        when(categoryRepository.findById(1))
                .thenReturn(Optional.of(existing));

        // Act
        categoryService.delete(1);

        // Assert
        verify(categoryRepository).findById(1);
        verify(categoryRepository).delete(existing);
    }
    @Test
    void delete_shouldThrowNotFoundWhenCategoryDoesNotExist()
    {
        // Arrange
        int categoryId = 999;

        when(categoryRepository.findById(categoryId))
                .thenReturn(Optional.empty());

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> categoryService.delete(categoryId));

        // Assert
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertEquals("Category not found", exception.getReason());

        verify(categoryRepository).findById(categoryId);
        verify(categoryRepository, never()).delete(any(Category.class));
    }
}
