package org.yearup.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.stereotype.Service;
import org.yearup.models.Product;
import org.yearup.repository.ProductRepository;

import java.math.BigDecimal;
import java.util.List;

@Service
public class ProductService
{
    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository)
    {
        this.productRepository = productRepository;
    }

    public List<Product> search(Integer categoryId, BigDecimal minPrice, BigDecimal maxPrice, String subCategory)
    {
        if ((categoryId != null && categoryId <= 0)
                || (minPrice != null && minPrice.signum() < 0)
                || (maxPrice != null && maxPrice.signum() < 0)
                || (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0))
        {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid category or price range");
        }
        List<Product> products = categoryId != null
                ? productRepository.findByCategoryId(categoryId)
                : productRepository.findAll();

        return products.stream()
                       .filter(p -> minPrice == null || p.getPrice().compareTo(minPrice) >= 0)
                       .filter(p -> maxPrice == null || p.getPrice().compareTo(maxPrice) <= 0)
                       .filter(p -> subCategory == null || subCategory.equalsIgnoreCase(p.getSubCategory()))
                       .toList();
    }

    public List<Product> listByCategoryId(int categoryId)
    {
        return productRepository.findByCategoryId(categoryId);
    }

    public Product getById(int productId)
    {
        return productRepository.findById(productId).orElse(null);
    }

    public Product create(Product product)
    {
        product.setProductId(0);
        if (product.getStock() == null)
        {
            product.setStock(0);
        }
        return save(product);
    }

    public Product update(int productId, Product product)
    {
        Product existing = productRepository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        existing.setName(product.getName());
        existing.setPrice(product.getPrice());
        existing.setCategoryId(product.getCategoryId());
        existing.setDescription(product.getDescription());
        existing.setSubCategory(product.getSubCategory());
        existing.setFeatured(product.isFeatured());
        existing.setImageUrl(product.getImageUrl());
        if (product.getStock() != null)
        {
            existing.setStock(product.getStock());
        }
        return save(existing);
    }

    public void delete(int productId)
    {
        try
        {
            productRepository.deleteById(productId);
        }
        catch (DataIntegrityViolationException e)
        {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Product is referenced by a cart or order", e);
        }
    }

    private Product save(Product product)
    {
        try
        {
            return productRepository.save(product);
        }
        catch (DataIntegrityViolationException e)
        {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product data violates a database constraint", e);
        }
    }
}
