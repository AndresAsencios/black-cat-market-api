package org.yearup.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.models.Category;
import org.yearup.models.Product;
import org.yearup.security.WebSecurityConfig;
import org.yearup.security.JwtAuthenticationEntryPoint;
import org.yearup.security.JwtAccessDeniedHandler;
import org.yearup.security.jwt.TokenProvider;
import org.yearup.service.CategoryService;
import org.yearup.service.ProductService;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CategoriesController.class)
@Import({
        WebSecurityConfig.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class
})
public class CategoriesControllerTest
{
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CategoryService categoryService;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private TokenProvider tokenProvider;

    // ==================== GET TESTS ====================

    // Get all categories
    @Test
    void getAll_shouldReturnCategories() throws Exception
    {
        // Arrange
        Category produce = new Category();
        produce.setCategoryId(1);
        produce.setName("Fresh Produce");

        Category dairy = new Category();
        dairy.setCategoryId(2);
        dairy.setName("Dairy & Eggs");

        when(categoryService.getAllCategories())
                .thenReturn(List.of(produce, dairy));

        // Act & Assert
        mockMvc.perform(get("/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Fresh Produce"))
                .andExpect(jsonPath("$[1].name").value("Dairy & Eggs"));

        verify(categoryService).getAllCategories();
    }

    // Get category by ID
    @Test
    void getById_shouldReturnCorrectCategory() throws Exception
    {
        // Arrange
        Category produce = new Category();
        produce.setCategoryId(1);
        produce.setName("Fresh Produce");
        produce.setDescription("Fresh fruits and vegetables");

        when(categoryService.getById(1))
                .thenReturn(produce);

        // Act & Assert
        mockMvc.perform(get("/categories/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").value(1))
                .andExpect(jsonPath("$.name").value("Fresh Produce"))
                .andExpect(jsonPath("$.description")
                        .value("Fresh fruits and vegetables"));

        verify(categoryService).getById(1);
    }

    // Get a nonexistent category
    @Test
    void getById_shouldReturnNotFound() throws Exception
    {
        // Arrange
        when(categoryService.getById(999))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Category not found"));

        // Act & Assert
        mockMvc.perform(get("/categories/999"))
                .andExpect(status().isNotFound());

        verify(categoryService).getById(999);
    }

    // Get products belonging to a category
    @Test
    void getProductsById_shouldReturnCategoryProducts() throws Exception
    {
        // Arrange
        Product apple = new Product();
        apple.setProductId(1);
        apple.setCategoryId(1);
        apple.setName("Apple");

        Product banana = new Product();
        banana.setProductId(2);
        banana.setCategoryId(1);
        banana.setName("Banana");

        when(productService.listByCategoryId(1))
                .thenReturn(List.of(apple, banana));

        // Act & Assert
        mockMvc.perform(get("/categories/1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Apple"))
                .andExpect(jsonPath("$[0].categoryId").value(1))
                .andExpect(jsonPath("$[1].name").value("Banana"))
                .andExpect(jsonPath("$[1].categoryId").value(1));

        verify(productService).listByCategoryId(1);
    }

    // ==================== POST TESTS ====================

    // Admin can create a category
    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void addCategory_asAdmin_shouldReturnCreated() throws Exception
    {
        // Arrange
        Category created = new Category();
        created.setCategoryId(4);
        created.setName("Frozen Foods");
        created.setDescription("Frozen meals and vegetables");

        when(categoryService.create(any(Category.class)))
                .thenReturn(created);

        // Act & Assert
        mockMvc.perform(post("/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "categoryId": 0,
                                "name": "Frozen Foods",
                                "description": "Frozen meals and vegetables"
                            }
                            """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryId").value(4))
                .andExpect(jsonPath("$.name").value("Frozen Foods"));

        verify(categoryService).create(any(Category.class));
    }

    // Regular user cannot create a category
    @Test
    @WithMockUser(username = "user", roles = "USER")
    void addCategory_asUser_shouldReturnForbidden() throws Exception
    {
        // Act & Assert
        mockMvc.perform(post("/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "categoryId": 0,
                                "name": "Frozen Foods",
                                "description": "Frozen meals and vegetables"
                            }
                            """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(categoryService);
    }

    // ==================== PUT TESTS ====================

    // Admin can update a category
    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void updateCategory_asAdmin_shouldReturnUpdatedCategory() throws Exception
    {
        // Arrange
        Category updated = new Category();
        updated.setCategoryId(1);
        updated.setName("Organic Produce");
        updated.setDescription("Organic fruits and vegetables");

        when(categoryService.update(eq(1), any(Category.class)))
                .thenReturn(updated);

        // Act & Assert
        mockMvc.perform(put("/categories/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "categoryId": 1,
                                "name": "Organic Produce",
                                "description": "Organic fruits and vegetables"
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").value(1))
                .andExpect(jsonPath("$.name").value("Organic Produce"))
                .andExpect(jsonPath("$.description")
                        .value("Organic fruits and vegetables"));

        verify(categoryService).update(eq(1), any(Category.class));
    }

    // Regular user cannot update a category
    @Test
    @WithMockUser(username = "user", roles = "USER")
    void updateCategory_asUser_shouldReturnForbidden() throws Exception
    {
        // Act & Assert
        mockMvc.perform(put("/categories/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "categoryId": 1,
                                "name": "Organic Produce",
                                "description": "Organic fruits and vegetables"
                            }
                            """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(categoryService);
    }

    // Admin cannot update a nonexistent category
    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void updateCategory_whenNotFound_shouldReturn404() throws Exception
    {
        // Arrange
        when(categoryService.update(eq(999), any(Category.class)))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Category not found"));

        // Act & Assert
        mockMvc.perform(put("/categories/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "categoryId": 999,
                                "name": "Organic Produce",
                                "description": "Organic fruits and vegetables"
                            }
                            """))
                .andExpect(status().isNotFound());

        verify(categoryService).update(eq(999), any(Category.class));
    }

    // ==================== DELETE TESTS ====================

    // Admin can delete a category
    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void deleteCategory_asAdmin_shouldReturnNoContent() throws Exception
    {
        // Act & Assert
        mockMvc.perform(delete("/categories/1"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(categoryService).delete(1);
    }

    // Regular user cannot delete a category
    @Test
    @WithMockUser(username = "user", roles = "USER")
    void deleteCategory_asUser_shouldReturnForbidden() throws Exception
    {
        // Act & Assert
        mockMvc.perform(delete("/categories/1"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(categoryService);
    }

    // Admin cannot delete a nonexistent category
    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void deleteCategory_whenNotFound_shouldReturn404() throws Exception
    {
        // Arrange
        doThrow(new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Category not found"))
                .when(categoryService).delete(999);

        // Act & Assert
        mockMvc.perform(delete("/categories/999"))
                .andExpect(status().isNotFound());

        verify(categoryService).delete(999);
    }
}