package com.bd.threadora.controller;


import com.bd.threadora.dto.report.DailySalesPoint;
import com.bd.threadora.dto.report.LowStockItemResponse;
import com.bd.threadora.dto.report.SalesSummaryResponse;
import com.bd.threadora.dto.report.TopProductResponse;
import com.bd.threadora.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * All endpoints here are covered by SecurityConfig's "/api/admin/**" -> ROLE_ADMIN rule.
 * "from"/"to" default to the last 30 days when not supplied, so the dashboard has a
 * sensible view on first load without the frontend needing to compute a default range.
 */
@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
@Tag(name = "Reports", description = "Admin-only sales analytics and inventory alerts")
@SecurityRequirement(name = "bearerAuth")
public class ReportController {

    private final ReportService reportService;

    @Operation(summary = "Sales summary", description = "Total orders/revenue/items sold and average order value for a date range.")
    @GetMapping("/summary")
    public ResponseEntity<SalesSummaryResponse> summary(
            @Parameter(description = "Defaults to 30 days before `to`")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Defaults to today")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {

        LocalDate[] range = resolveRange(from, to);
        return ResponseEntity.ok(reportService.getSalesSummary(range[0], range[1]));
    }

    @Operation(summary = "Daily revenue chart data")
    @GetMapping("/daily-sales")
    public ResponseEntity<List<DailySalesPoint>> dailySales(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {

        LocalDate[] range = resolveRange(from, to);
        return ResponseEntity.ok(reportService.getDailySales(range[0], range[1]));
    }

    @Operation(summary = "Best-selling products", description = "Ranked by quantity sold, descending.")
    @GetMapping("/top-products")
    public ResponseEntity<List<TopProductResponse>> topProducts(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "10") int limit) {

        LocalDate[] range = resolveRange(from, to);
        return ResponseEntity.ok(reportService.getTopProducts(range[0], range[1], limit));
    }

    @Operation(summary = "Low-stock products", description = "Products whose available quantity is at or below their reorder level.")
    @GetMapping("/low-stock")
    public ResponseEntity<List<LowStockItemResponse>> lowStock() {
        return ResponseEntity.ok(reportService.getLowStockItems());
    }

    private LocalDate[] resolveRange(LocalDate from, LocalDate to) {
        LocalDate effectiveTo = to != null ? to : LocalDate.now();
        LocalDate effectiveFrom = from != null ? from : effectiveTo.minusDays(30);
        return new LocalDate[]{effectiveFrom, effectiveTo};
    }
}
