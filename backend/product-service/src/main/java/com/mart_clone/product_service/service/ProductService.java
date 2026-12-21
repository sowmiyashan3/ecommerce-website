package com.mart_clone.product_service.service;

import com.mart_clone.common.web.ApiException;
import com.mart_clone.product_service.dto.AddImageRequest;
import com.mart_clone.product_service.dto.CategoryDTO;
import com.mart_clone.product_service.dto.CreateProductRequest;
import com.mart_clone.product_service.dto.ProductDTO;
import com.mart_clone.product_service.model.Category;
import com.mart_clone.product_service.model.Product;
import com.mart_clone.product_service.model.ProductImage;
import com.mart_clone.product_service.repository.CategoryRepository;
import com.mart_clone.product_service.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService {

    private static final Set<String> SORTABLE = Set.of("id", "name", "price", "rating", "createdAt");
    private static final int MAX_PAGE_SIZE = 100;

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public Page<ProductDTO> getAllProducts(int page, int size, String sortBy, String direction) {
        if (!SORTABLE.contains(sortBy)) {
            throw ApiException.badRequest("sortBy must be one of " + SORTABLE);
        }
        Sort sort = "desc".equalsIgnoreCase(direction) ? Sort.by(sortBy).descending() : Sort.by(sortBy).ascending();
        return productRepository.findByIsActive(true, pageable(page, size, sort)).map(this::toDto);
    }

    public ProductDTO getProductById(Long id) {
        return productRepository.findById(id)
            .filter(p -> Boolean.TRUE.equals(p.getIsActive()))
            .map(this::toDto)
            .orElseThrow(() -> ApiException.notFound("Product not found"));
    }

    public Page<ProductDTO> getProductsByCategory(Long categoryId, int page, int size) {
        return productRepository.findByCategoryIdAndIsActive(categoryId, true, pageable(page, size, Sort.by("id")))
            .map(this::toDto);
    }

    public Page<ProductDTO> searchProducts(String query, int page, int size) {
        return productRepository.searchProducts(query.trim(), pageable(page, size, Sort.unsorted())).map(this::toDto);
    }

    public List<ProductDTO> getTopDeals(int limit) {
        return productRepository.findTopDeals(PageRequest.of(0, Math.min(Math.max(limit, 1), MAX_PAGE_SIZE)))
            .stream().map(this::toDto).toList();
    }

    public List<CategoryDTO> getCategories() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
            .map(c -> new CategoryDTO(c.getId(), c.getName()))
            .toList();
    }

    @Transactional
    public ProductDTO createProduct(CreateProductRequest request) {
        if (productRepository.findBySku(request.sku()).isPresent()) {
            throw ApiException.conflict("SKU already exists");
        }
        Category category = categoryRepository.findById(request.categoryId())
            .orElseThrow(() -> ApiException.badRequest("Category not found"));

        Product product = Product.builder()
            .name(request.name())
            .description(request.description())
            .brand(request.brand())
            .price(request.price())
            .originalPrice(request.originalPrice())
            .sku(request.sku())
            .category(category)
            .rating(request.rating())
            .stockQuantity(request.stockQuantity() == null ? 0 : request.stockQuantity())
            .build();

        // Images were silently dropped before (issue 8).
        List<String> urls = request.imageUrls() == null ? List.of() : request.imageUrls();
        for (int i = 0; i < urls.size(); i++) {
            product.addImage(urls.get(i), i == 0);
        }
        return toDto(productRepository.save(product));
    }

    @Transactional
    public ProductDTO addImage(Long productId, AddImageRequest request) {
        Product product = productRepository.findById(productId)
            .orElseThrow(() -> ApiException.notFound("Product not found"));
        product.addImage(request.imageUrl(), request.primary() || product.getImages().isEmpty());
        return toDto(productRepository.save(product));
    }

    private static Pageable pageable(int page, int size, Sort sort) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), sort);
    }

    private ProductDTO toDto(Product product) {
        List<String> urls = product.getImages().stream().map(ProductImage::getImageUrl).toList();
        String primary = product.getImages().stream()
            .filter(img -> Boolean.TRUE.equals(img.getIsPrimary()))
            .map(ProductImage::getImageUrl)
            .findFirst()
            .orElse(urls.isEmpty() ? null : urls.get(0));
        Category category = product.getCategory();
        return new ProductDTO(product.getId(), product.getName(), product.getDescription(), product.getBrand(),
            product.getPrice(), product.getOriginalPrice(), product.getSku(),
            category != null ? category.getName() : null, category != null ? category.getId() : null,
            product.getIsActive(), product.getRating(), product.getReviewCount(), urls, primary,
            product.getStockQuantity());
    }
}
