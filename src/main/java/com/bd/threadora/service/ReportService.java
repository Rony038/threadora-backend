package com.bd.threadora.service;


import com.bd.threadora.dto.report.DailySalesPoint;
import com.bd.threadora.dto.report.LowStockItemResponse;
import com.bd.threadora.dto.report.SalesSummaryResponse;
import com.bd.threadora.dto.report.TopProductResponse;
import com.bd.threadora.entity.ProductVariant;
import com.bd.threadora.repository.OrderItemRepository;
import com.bd.threadora.repository.OrderRepository;
import com.bd.threadora.repository.ProductVariantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductVariantRepository productVariantRepository;

    @Transactional(readOnly = true)
    public SalesSummaryResponse getSalesSummary(LocalDate from, LocalDate to) {
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.atTime(LocalTime.MAX);

        Object[] row = orderRepository.getOrderCountAndRevenue(start, end);
        long totalOrders = ((Number) row[0]).longValue();
        BigDecimal totalRevenue = (BigDecimal) row[1];

        Long totalItemsSold = orderItemRepository.sumQuantitySoldBetween(start, end);

        BigDecimal averageOrderValue = totalOrders > 0
                ? totalRevenue.divide(BigDecimal.valueOf(totalOrders), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return SalesSummaryResponse.builder()
                .from(from)
                .to(to)
                .totalOrders(totalOrders)
                .totalItemsSold(totalItemsSold != null ? totalItemsSold : 0)
                .totalRevenue(totalRevenue)
                .averageOrderValue(averageOrderValue)
                .build();
    }

    @Transactional(readOnly = true)
    public List<DailySalesPoint> getDailySales(LocalDate from, LocalDate to) {
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.atTime(LocalTime.MAX);

        List<Object[]> rows = orderRepository.getDailySales(start, end);

        return rows.stream()
                .map(r -> DailySalesPoint.builder()
                        .date(toLocalDate(r[0]))
                        .orderCount(((Number) r[1]).longValue())
                        .revenue((BigDecimal) r[2])
                        .build())
                .toList();
    }

    // the PostgreSQL driver can return DATE() results as either java.sql.Date or
    // LocalDate depending on driver version - handle both to avoid a ClassCastException
    private LocalDate toLocalDate(Object value) {
        if (value instanceof LocalDate localDate) {
            return localDate;
        }
        if (value instanceof java.sql.Date sqlDate) {
            return sqlDate.toLocalDate();
        }
        throw new IllegalStateException("Unexpected date type from query: " + value.getClass());
    }

    @Transactional(readOnly = true)
    public List<TopProductResponse> getTopProducts(LocalDate from, LocalDate to, int limit) {
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.atTime(LocalTime.MAX);

        List<Object[]> rows = orderItemRepository.findTopProducts(start, end, PageRequest.of(0, limit));

        return rows.stream()
                .map(r -> TopProductResponse.builder()
                        .productId((Long) r[0])
                        .productName((String) r[1])
                        .quantitySold(((Number) r[2]).longValue())
                        .revenue((BigDecimal) r[3])
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LowStockItemResponse> getLowStockItems() {
        List<ProductVariant> lowStock = productVariantRepository.findLowStock();

        return lowStock.stream()
                .map(v -> LowStockItemResponse.builder()
                        .variantId(v.getId())
                        .productId(v.getProduct().getId())
                        .productName(v.getProduct().getName())
                        .color(v.getColor())
                        .size(v.getSize())
                        .sku(v.getSku())
                        .quantity(v.getQuantity())
                        .reservedQuantity(v.getReservedQuantity())
                        .availableQuantity(v.getAvailableQuantity())
                        .reorderLevel(v.getReorderLevel())
                        .build())
                .toList();
    }
}
