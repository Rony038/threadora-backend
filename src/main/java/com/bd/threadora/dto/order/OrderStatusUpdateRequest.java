package com.bd.threadora.dto.order;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class OrderStatusUpdateRequest {

    @NotBlank(message = "Status is required")
    private String status; // CONFIRMED, SHIPPED, DELIVERED, CANCELLED, RETURNED

    private String note;
}
