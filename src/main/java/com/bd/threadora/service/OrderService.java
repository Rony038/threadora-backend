package com.bd.threadora.service;


import com.bd.threadora.dto.order.CheckoutRequest;
import com.bd.threadora.dto.order.OrderResponse;
import com.bd.threadora.entity.*;
import com.bd.threadora.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository statusHistoryRepository;
    private final CartRepository cartRepository;
    private final AddressRepository addressRepository;
    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;
    private final ProductService productService;
    private final SslCommerzService sslCommerzService;

    private static final BigDecimal DEFAULT_SHIPPING_CHARGE = BigDecimal.valueOf(60);

    @Transactional
    public OrderResponse checkout(Long userId, CheckoutRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("Cart is empty"));

        if (cart.getItems().isEmpty()) {
            throw new IllegalArgumentException("Cannot checkout with an empty cart");
        }

        Address address = addressRepository.findById(request.getShippingAddressId())
                .orElseThrow(() -> new IllegalArgumentException("Shipping address not found"));
        if (!address.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("This address does not belong to the current user");
        }

        BigDecimal subtotal = cart.getItems().stream()
                .map(i -> i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal shippingCharge = request.getShippingCharge() != null
                ? request.getShippingCharge() : DEFAULT_SHIPPING_CHARGE;

        BigDecimal total = subtotal.add(shippingCharge);

        Order order = Order.builder()
                .orderNumber(generateOrderNumber())
                .user(user)
                .shippingAddress(address)
                .subtotal(subtotal)
                .discount(BigDecimal.ZERO)
                .shippingCharge(shippingCharge)
                .total(total)
                .status("PENDING")
                .build();

        order = orderRepository.save(order);

        // build order items from cart items (snapshotting name/sku/color/size/price) and reserve stock for each
        for (CartItem cartItem : cart.getItems()) {
            ProductVariant variant = cartItem.getVariant();
            Product product = variant.getProduct();

            // throws if not enough available stock -> whole transaction rolls back
            productService.reserveStock(variant.getId(), cartItem.getQuantity(), order.getId());

            OrderItem orderItem = OrderItem.builder()
                    .order(order)
                    .variant(variant)
                    .productNameSnapshot(product.getName())
                    .skuSnapshot(variant.getSku())
                    .colorSnapshot(variant.getColor())
                    .sizeSnapshot(variant.getSize())
                    .unitPriceSnapshot(cartItem.getUnitPrice())
                    .quantity(cartItem.getQuantity())
                    .subtotal(cartItem.getUnitPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity())))
                    .build();
            order.getItems().add(orderItem);
        }
        order = orderRepository.save(order);

        logStatus(order, "PENDING", "Order placed, awaiting payment/confirmation");

        String paymentMethod = request.getPaymentMethod().toUpperCase();
        Payment payment = Payment.builder()
                .order(order)
                .method(paymentMethod)
                .amount(total)
                .status("PENDING")
                .build();

        String gatewayUrl = null;

        if ("COD".equals(paymentMethod)) {
            // no online payment needed - confirm the order and deduct stock right away
            payment.setStatus("PENDING"); // cash not collected yet, but order proceeds to fulfillment
            paymentRepository.save(payment);

            confirmOrder(order);
        } else {
            String transactionId = "ORD" + order.getId() + "-" + UUID.randomUUID().toString().substring(0, 8);
            payment.setTransactionId(transactionId);
            paymentRepository.save(payment);

            gatewayUrl = sslCommerzService.initiateSession(order, user, transactionId);
        }

        // cart is cleared once the order has been created, regardless of payment outcome
        cart.getItems().clear();
        cartRepository.save(cart);

        return toResponse(order, payment, gatewayUrl);
    }

    /**
     * Called by PaymentService after SSLCommerz validates a successful transaction.
     */
    @Transactional
    public void confirmOrder(Order order) {
        for (OrderItem item : order.getItems()) {
            productService.confirmStockDeduction(item.getVariant().getId(), item.getQuantity(), order.getId());
        }
        order.setStatus("CONFIRMED");
        orderRepository.save(order);
        logStatus(order, "CONFIRMED", "Payment confirmed / order accepted");
    }

    /**
     * Called by PaymentService when payment fails or is cancelled: releases reserved
     * stock back to available inventory.
     */
    @Transactional
    public void cancelOrder(Order order, String reason) {
        for (OrderItem item : order.getItems()) {
            productService.releaseReservedStock(item.getVariant().getId(), item.getQuantity(), order.getId());
        }
        order.setStatus("CANCELLED");
        orderRepository.save(order);
        logStatus(order, "CANCELLED", reason);
    }

    @Transactional
    public OrderResponse adminUpdateStatus(Long orderId, String status, String note) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));

        String previousStatus = order.getStatus();
        String newStatus = status.toUpperCase();

        boolean isCancelling = newStatus.equals("CANCELLED") || newStatus.equals("RETURNED");

        if (isCancelling && !previousStatus.equals("CANCELLED") && !previousStatus.equals("RETURNED")) {
            if (previousStatus.equals("PENDING")) {
                // stock was only reserved, never physically deducted
                for (OrderItem item : order.getItems()) {
                    productService.releaseReservedStock(item.getVariant().getId(), item.getQuantity(), order.getId());
                }
            } else {
                // CONFIRMED/SHIPPED/DELIVERED - physical stock was already deducted, so add it back
                for (OrderItem item : order.getItems()) {
                    productService.restoreStockForCancelledOrder(item.getVariant().getId(), item.getQuantity(), order.getId());
                }
            }
        }

        order.setStatus(newStatus);
        orderRepository.save(order);
        logStatus(order, newStatus, note);

        Payment latestPayment = paymentRepository.findByOrderId(orderId).stream()
                .max((a, b) -> a.getCreatedAt().compareTo(b.getCreatedAt()))
                .orElse(null);

        return toResponse(order, latestPayment, null);
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> getMyOrders(Long userId, Pageable pageable) {
        return orderRepository.findByUserIdOrderByPlacedAtDesc(userId, pageable)
                .map(o -> toResponse(o, latestPayment(o.getId()), null));
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> adminGetOrders(String status, Pageable pageable) {
        return orderRepository.searchAdmin(status, pageable)
                .map(o -> toResponse(o, latestPayment(o.getId()), null));
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderDetail(Long userId, Long orderId, boolean isAdmin) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));

        if (!isAdmin && !order.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("This order does not belong to the current user");
        }

        return toResponse(order, latestPayment(orderId), null);
    }

    private Payment latestPayment(Long orderId) {
        return paymentRepository.findByOrderId(orderId).stream()
                .max((a, b) -> a.getCreatedAt().compareTo(b.getCreatedAt()))
                .orElse(null);
    }

    private void logStatus(Order order, String status, String note) {
        OrderStatusHistory history = OrderStatusHistory.builder()
                .order(order)
                .status(status)
                .note(note)
                .build();
        statusHistoryRepository.save(history);
    }

    private String generateOrderNumber() {
        String datePart = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String randomPart = String.valueOf(System.currentTimeMillis() % 100000);
        return "ORD-" + datePart + "-" + randomPart;
    }

    private OrderResponse toResponse(Order order, Payment payment, String gatewayUrlOverride) {
        List<OrderResponse.OrderItemDto> itemDtos = order.getItems().stream()
                .map(i -> OrderResponse.OrderItemDto.builder()
                        .variantId(i.getVariant().getId())
                        .productName(i.getProductNameSnapshot())
                        .sku(i.getSkuSnapshot())
                        .color(i.getColorSnapshot())
                        .size(i.getSizeSnapshot())
                        .unitPrice(i.getUnitPriceSnapshot())
                        .quantity(i.getQuantity())
                        .subtotal(i.getSubtotal())
                        .build())
                .toList();

        return OrderResponse.builder()
                .id(order.getId())
                .orderNumber(order.getOrderNumber())
                .status(order.getStatus())
                .subtotal(order.getSubtotal())
                .discount(order.getDiscount())
                .shippingCharge(order.getShippingCharge())
                .total(order.getTotal())
                .shippingRecipientName(order.getShippingAddress() != null
                        ? order.getShippingAddress().getRecipientName() : null)
                .shippingAddressLine(order.getShippingAddress() != null
                        ? order.getShippingAddress().getAddressLine() : null)
                .placedAt(order.getPlacedAt())
                .items(itemDtos)
                .paymentMethod(payment != null ? payment.getMethod() : null)
                .paymentStatus(payment != null ? payment.getStatus() : null)
                .paymentGatewayUrl(gatewayUrlOverride)
                .build();
    }
}
