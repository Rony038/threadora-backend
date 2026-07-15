package com.bd.threadora.controller;


import com.bd.threadora.dto.order.CheckoutRequest;
import com.bd.threadora.dto.order.OrderResponse;
import com.bd.threadora.dto.order.OrderStatusUpdateRequest;
import com.bd.threadora.security.CurrentUserProvider;
import com.bd.threadora.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@Tag(name = "Orders", description = "Checkout, order history, and admin order management")
@SecurityRequirement(name = "bearerAuth")
public class OrderController {

    private final OrderService orderService;
    private final CurrentUserProvider currentUserProvider;

    // ---------- Customer ----------

    @Operation(summary = "Checkout the current cart",
            description = "Reserves stock and creates the order. For COD it's confirmed immediately; "
                    + "for BKASH/NAGAD/CARD the response includes `paymentGatewayUrl` to redirect the browser to.")
    @PostMapping("/api/orders/checkout")
    public ResponseEntity<OrderResponse> checkout(@Valid @RequestBody CheckoutRequest request) {
        Long userId = currentUserProvider.getCurrentUserId();
        return ResponseEntity.ok(orderService.checkout(userId, request));
    }

    @Operation(summary = "Get the current user's order history")
    @GetMapping("/api/orders/my")
    public ResponseEntity<Page<OrderResponse>> myOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Long userId = currentUserProvider.getCurrentUserId();
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(orderService.getMyOrders(userId, pageable));
    }

    @Operation(summary = "Get one order's detail", description = "Customers can only view their own orders; admins can view any.")
    @GetMapping("/api/orders/{id}")
    public ResponseEntity<OrderResponse> getOrder(@PathVariable Long id) {
        Long userId = currentUserProvider.getCurrentUserId();
        boolean isAdmin = "ADMIN".equals(currentUserProvider.getCurrentUser().getRole());
        return ResponseEntity.ok(orderService.getOrderDetail(userId, id, isAdmin));
    }

    // ---------- Admin ----------

    @Operation(summary = "Admin: list all orders", description = "Optionally filter by status.")
    @GetMapping("/api/admin/orders")
    public ResponseEntity<Page<OrderResponse>> adminList(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(orderService.adminGetOrders(status, pageable));
    }

    @Operation(summary = "Admin: update an order's status",
            description = "CONFIRMED/SHIPPED/DELIVERED move it forward; CANCELLED/RETURNED automatically "
                    + "restores stock if it had already been physically deducted.")
    @PatchMapping("/api/admin/orders/{id}/status")
    public ResponseEntity<OrderResponse> updateStatus(@PathVariable Long id,
                                                       @Valid @RequestBody OrderStatusUpdateRequest request) {
        return ResponseEntity.ok(orderService.adminUpdateStatus(id, request.getStatus(), request.getNote()));
    }
}
