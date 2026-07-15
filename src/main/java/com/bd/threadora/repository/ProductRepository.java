package com.bd.threadora.repository;

import com.bd.threadora.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findBySlug(String slug);

    boolean existsBySlug(String slug);

    // Public storefront listing: only ACTIVE products, optional category/keyword filter
    @Query("""
            SELECT p FROM Product p
            WHERE p.status = 'ACTIVE'
            AND (:categoryId IS NULL OR p.category.id = :categoryId)
            AND (:keyword IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<Product> searchActive(@Param("categoryId") Long categoryId,
                                @Param("keyword") String keyword,
                                Pageable pageable);

    // Admin listing: all statuses, optional keyword filter (matches name or style code)
    @Query("""
            SELECT p FROM Product p
            WHERE (:keyword IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(p.styleCode) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<Product> searchAdmin(@Param("keyword") String keyword, Pageable pageable);
}
