package com.bd.threadora.repository;

import com.bd.threadora.entity.ProductImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductImageRepository extends JpaRepository<ProductImage, Long> {

    List<ProductImage> findByProductIdOrderBySortOrder(Long productId);

    List<ProductImage> findByVariantIdOrderBySortOrder(Long variantId);
}
