package com.bd.threadora.dto.order;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderResponse {
    private Long id;
    private String orderNumber;
    private String status;
    private BigDecimal subtotal;
    private BigDecimal discount;
    private BigDecimal shippingCharge;
    private BigDecimal total;
    private String shippingRecipientName;
    private String shippingAddressLine;
    private LocalDateTime placedAt;
    private List<OrderItemDto> items;
    private String paymentMethod;   // latest payment attempt's method
    private String paymentStatus;   // latest payment attempt's status
    private String paymentGatewayUrl; // redirect URL for online payment, null for COD

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderItemDto {
        private Long variantId;
        private String productName;
        private String sku;
        private String color;
        private String size;
        private BigDecimal unitPrice;
        private int quantity;
        private BigDecimal subtotal;
    }
}
