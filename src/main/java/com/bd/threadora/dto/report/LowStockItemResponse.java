package com.bd.threadora.dto.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LowStockItemResponse {
    private Long variantId;
    private Long productId;
    private String productName;
    private String color;
    private String size;
    private String sku;
    private int quantity;
    private int reservedQuantity;
    private int availableQuantity;
    private int reorderLevel;
}
