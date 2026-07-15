package com.bd.threadora.dto.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SalesSummaryResponse {
    private LocalDate from;
    private LocalDate to;
    private long totalOrders;
    private long totalItemsSold;
    private BigDecimal totalRevenue;
    private BigDecimal averageOrderValue;
}
