package com.bd.threadora.dto.product;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductResponse {
    private Long id;
    private String name;
    private String slug;
    private String styleCode;
    private String description;
    private String brand;
    private Long categoryId;
    private String categoryName;
    private BigDecimal basePrice;
    private BigDecimal discountPrice;
    private String status;
    private List<ProductImageDto> images;
    private List<ProductVariantResponse> variants;

    // convenience rollups so the storefront can show "12 in stock" without
    // the frontend having to sum the variant list itself
    private int totalAvailableQuantity;
    private List<String> availableColors;
    private List<String> availableSizes;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductImageDto {
        private Long id;
        private Long variantId; // null = general product image
        private String imageUrl;
        private boolean primary;
        private int sortOrder;
    }
}
