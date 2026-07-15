package com.bd.threadora.dto.product;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
public class ProductRequest {

    @NotBlank(message = "Product name is required")
    private String name;

    // optional internal reference code, e.g. "TSH-SKULL" - NOT a SKU, not unique
    private String styleCode;

    private String description;

    private String brand;

    private Long categoryId;

    @NotNull(message = "Base price is required")
    @DecimalMin(value = "0.0", inclusive = true, message = "Price must be positive")
    private BigDecimal basePrice;

    private BigDecimal discountPrice;

    // DRAFT, ACTIVE, INACTIVE
    private String status = "DRAFT";

    // optional - create the product with its first variant(s) in one call.
    // more variants can be added later via the dedicated variant endpoints.
    @Valid
    private List<ProductVariantRequest> variants = new ArrayList<>();
}
