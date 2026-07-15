package com.bd.threadora.dto.cart;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AddCartItemRequest {

    @NotNull(message = "Variant id is required")
    private Long variantId; // the specific color+size the customer picked

    @Min(value = 1, message = "Quantity must be at least 1")
    private int quantity = 1;
}
