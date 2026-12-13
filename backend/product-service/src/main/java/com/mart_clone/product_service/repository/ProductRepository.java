package com.mart_clone.product_service.repository;

import com.mart_clone.product_service.model.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
       Optional<Product> findBySku(String sku);
    
       Page<Product> findByIsActive(Boolean isActive, Pageable pageable);
    
       Page<Product> findByCategoryIdAndIsActive(Long categoryId, Boolean isActive, Pageable pageable);
    
       @Query(value = "SELECT * FROM products WHERE is_active = true AND " +
              "(LOWER(name) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
              "LOWER(COALESCE(description, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
              "LOWER(COALESCE(brand, '')) LIKE LOWER(CONCAT('%', :query, '%')))",
              countQuery = "SELECT COUNT(*) FROM products WHERE is_active = true AND " +
              "(LOWER(name) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
              "LOWER(COALESCE(description, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
              "LOWER(COALESCE(brand, '')) LIKE LOWER(CONCAT('%', :query, '%')))",
              nativeQuery = true)
       Page<Product> searchProducts(@Param("query") String query, Pageable pageable);
    
       @Query("SELECT p FROM Product p WHERE p.isActive = true AND p.originalPrice IS NOT NULL " +
              "ORDER BY (p.originalPrice - p.price) DESC")
       List<Product> findTopDeals(Pageable pageable);

       /**
        * Takes {@code quantity} off the stock in ONE SQL statement, so two orders processed at
        * the same time can't both read "5" and both write "4". Never goes below 0.
        */
       @Modifying
       @Query(value = "UPDATE products SET stock_quantity = CASE WHEN stock_quantity >= :quantity "
              + "THEN stock_quantity - :quantity ELSE 0 END WHERE id = :id AND stock_quantity IS NOT NULL",
              nativeQuery = true)
       int decreaseStock(@Param("id") Long id, @Param("quantity") int quantity);

       @Modifying
       @Query(value = "UPDATE products SET stock_quantity = :stock WHERE stock_quantity IS NULL", nativeQuery = true)
       int fillMissingStock(@Param("stock") int stock);
}
