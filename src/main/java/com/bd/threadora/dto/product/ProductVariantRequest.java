package com.bd.threadora.dto.product;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductVariantRequest {

    private String color;   // e.g. "Black" - optional
    private String size;    // e.g. "M" or "32" - optional

    @NotBlank(message = "Variant SKU is required")
    private String sku;

    private BigDecimal priceOverride; // null = use product's base price

    private Integer initialStock = 0;

    private Integer reorderLevel = 5;

    private boolean active = true;
}
