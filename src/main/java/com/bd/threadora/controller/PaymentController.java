package com.bd.threadora.controller;


import com.bd.threadora.entity.Order;
import com.bd.threadora.entity.Payment;
import com.bd.threadora.repository.PaymentRepository;
import com.bd.threadora.service.OrderService;
import com.bd.threadora.service.SslCommerzService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Map;

/**
 * SSLCommerz posts (application/x-www-form-urlencoded, method=POST) to these three
 * URLs after the customer finishes on their payment page, and separately calls the
 * IPN url as a server-to-server callback. All of these must be public (see
 * SecurityConfig: "/api/payments/ipn", "/api/payments/callback/**").
 *
 * IMPORTANT: never trust tran_id/status from the callback body alone - always
 * re-validate with SSLCommerz's validation API using val_id (done in SslCommerzService).
 */
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Payments", description = "Called by SSLCommerz, not the frontend directly - documented here for reference only")
@SecurityRequirements
public class PaymentController {

    private final PaymentRepository paymentRepository;
    private final OrderService orderService;
    private final SslCommerzService sslCommerzService;

    // where to send the customer's browser after we've processed the result
    @Value("${app.frontend-url:http://localhost:4200}")
    private String frontendUrl;

    @Operation(summary = "SSLCommerz success redirect (browser)")
    @PostMapping("/callback/success")
    public ResponseEntity<Void> success(@RequestParam Map<String, String> params) {
        boolean confirmed = processPaymentResult(params);
        String redirect = frontendUrl + (confirmed
                ? "/order-confirmation?status=success&tran_id=" + params.get("tran_id")
                : "/order-confirmation?status=error&tran_id=" + params.get("tran_id"));
        return ResponseEntity.status(302).location(URI.create(redirect)).build();
    }

    @Operation(summary = "SSLCommerz failure redirect (browser)")
    @PostMapping("/callback/fail")
    public ResponseEntity<Void> fail(@RequestParam Map<String, String> params) {
        markFailedOrCancelled(params.get("tran_id"), "Payment failed at gateway");
        String redirect = frontendUrl + "/order-confirmation?status=failed&tran_id=" + params.get("tran_id");
        return ResponseEntity.status(302).location(URI.create(redirect)).build();
    }

    @Operation(summary = "SSLCommerz cancel redirect (browser)")
    @PostMapping("/callback/cancel")
    public ResponseEntity<Void> cancel(@RequestParam Map<String, String> params) {
        markFailedOrCancelled(params.get("tran_id"), "Customer cancelled payment");
        String redirect = frontendUrl + "/order-confirmation?status=cancelled&tran_id=" + params.get("tran_id");
        return ResponseEntity.status(302).location(URI.create(redirect)).build();
    }

    /**
     * Server-to-server callback - the authoritative source of truth. Even if the
     * customer closes their browser before the success redirect completes, this
     * still arrives and confirms the order.
     */
    @Operation(summary = "SSLCommerz IPN (server-to-server)", description = "Source of truth for payment confirmation.")
    @PostMapping("/ipn")
    public ResponseEntity<String> ipn(@RequestParam Map<String, String> params) {
        boolean confirmed = processPaymentResult(params);
        return ResponseEntity.ok(confirmed ? "OK" : "IGNORED");
    }

    private boolean processPaymentResult(Map<String, String> params) {
        String tranId = params.get("tran_id");
        String valId = params.get("val_id");

        if (tranId == null || valId == null) {
            log.warn("Payment callback missing tran_id/val_id: {}", params);
            return false;
        }

        Payment payment = paymentRepository.findByTransactionId(tranId).orElse(null);
        if (payment == null) {
            log.warn("No payment found for tran_id: {}", tranId);
            return false;
        }

        // idempotency guard - IPN and success-redirect can both arrive for the same transaction
        if ("SUCCESS".equals(payment.getStatus())) {
            return true;
        }

        boolean valid = sslCommerzService.validateTransaction(valId);
        if (!valid) {
            markFailedOrCancelled(tranId, "SSLCommerz validation failed");
            return false;
        }

        payment.setValId(valId);
        payment.setStatus("SUCCESS");
        paymentRepository.save(payment);

        Order order = payment.getOrder();
        orderService.confirmOrder(order);
        return true;
    }

    private void markFailedOrCancelled(String tranId, String reason) {
        if (tranId == null) return;

        paymentRepository.findByTransactionId(tranId).ifPresent(payment -> {
            if ("SUCCESS".equals(payment.getStatus())) {
                return; // already confirmed via IPN, don't downgrade
            }
            payment.setStatus("FAILED");
            paymentRepository.save(payment);

            Order order = payment.getOrder();
            if ("PENDING".equals(order.getStatus())) {
                orderService.cancelOrder(order, reason);
            }
        });
    }
}
