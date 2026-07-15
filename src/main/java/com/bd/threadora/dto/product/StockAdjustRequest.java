package com.bd.threadora.dto.product;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class StockAdjustRequest {

    @NotNull(message = "Quantity change is required")
    private Integer changeQty; // positive to add, negative to remove

    @NotBlank(message = "Reason is required")
    private String reason; // RESTOCK, ADJUSTMENT, RETURN

    private String note;
}
