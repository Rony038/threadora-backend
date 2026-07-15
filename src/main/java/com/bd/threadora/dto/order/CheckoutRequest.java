package com.bd.threadora.dto.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CheckoutRequest {

    @NotNull(message = "Shipping address is required")
    private Long shippingAddressId;

    @NotBlank(message = "Payment method is required")
    private String paymentMethod; // BKASH, NAGAD, CARD, COD

    // optional - if not provided, service applies a default flat rate
    private BigDecimal shippingCharge;
}
