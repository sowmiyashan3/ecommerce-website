package com.mart_clone.product_service.controller;

import com.mart_clone.common.web.MessageResponse;
import com.mart_clone.product_service.dto.AddImageRequest;
import com.mart_clone.product_service.dto.CategoryDTO;
import com.mart_clone.product_service.dto.CreateProductRequest;
import com.mart_clone.product_service.dto.ProductDTO;
import com.mart_clone.product_service.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Served under /api/products. Reading the catalogue is public; changing it needs ROLE_ADMIN. */
@RestController
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping("/all")
    public Page<ProductDTO> getAllProducts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "asc") String direction) {
        return productService.getAllProducts(page, size, sortBy, direction);
    }

    @GetMapping("/categories")
    public List<CategoryDTO> getCategories() {
        return productService.getCategories();
    }

    @GetMapping("/category/{categoryId}")
    public Page<ProductDTO> getProductsByCategory(
            @PathVariable Long categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return productService.getProductsByCategory(categoryId, page, size);
    }

    @GetMapping("/search")
    public Page<ProductDTO> searchProducts(
            @RequestParam String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return productService.searchProducts(q, page, size);
    }

    @GetMapping("/deals")
    public List<ProductDTO> getTopDeals(@RequestParam(defaultValue = "10") int limit) {
        return productService.getTopDeals(limit);
    }

    @GetMapping("/health")
    public MessageResponse health() {
        return new MessageResponse("Product service is running");
    }

    @GetMapping("/{id:\\d+}")
    public ProductDTO getProduct(@PathVariable Long id) {
        return productService.getProductById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public ProductDTO createProduct(@Valid @RequestBody CreateProductRequest request) {
        return productService.createProduct(request);
    }

    /** Attach an image URL (for example a file you uploaded to S3) to a product. */
    @PostMapping("/{id:\\d+}/images")
    @PreAuthorize("hasRole('ADMIN')")
    public ProductDTO addImage(@PathVariable Long id, @Valid @RequestBody AddImageRequest request) {
        return productService.addImage(id, request);
    }
}
