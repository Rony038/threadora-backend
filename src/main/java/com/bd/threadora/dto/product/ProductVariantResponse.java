package com.bd.threadora.dto.product;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductVariantResponse {
    private Long id;
    private String color;
    private String size;
    private String sku;
    private BigDecimal effectivePrice; // priceOverride if set, else product's base price
    private int quantity;
    private int reservedQuantity;
    private int availableQuantity;
    private int reorderLevel;
    private boolean active;
}
