package com.bd.threadora.repository;

import com.bd.threadora.entity.ProductVariant;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {

    List<ProductVariant> findByProductId(Long productId);

    boolean existsBySku(String sku);

    Optional<ProductVariant> findBySku(String sku);

    // checks for a duplicate color+size combo within the same product
    boolean existsByProductIdAndColorAndSize(Long productId, String color, String size);

    // Pessimistic lock to prevent race conditions when two orders touch the same
    // variant's stock at the same time.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM ProductVariant v WHERE v.id = :variantId")
    Optional<ProductVariant> findByIdForUpdate(@Param("variantId") Long variantId);

    @Query("SELECT v FROM ProductVariant v WHERE (v.quantity - v.reservedQuantity) <= v.reorderLevel AND v.active = true")
    List<ProductVariant> findLowStock();
}
