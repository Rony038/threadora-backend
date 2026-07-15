package com.bd.threadora.repository;

import com.bd.threadora.entity.OrderItem;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    // only counts orders that actually went through (excludes PENDING/CANCELLED)
    @Query("""
            SELECT COALESCE(SUM(oi.quantity), 0)
            FROM OrderItem oi
            WHERE oi.order.status IN ('CONFIRMED','SHIPPED','DELIVERED')
            AND oi.order.placedAt BETWEEN :from AND :to
            """)
    Long sumQuantitySoldBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    // returns [productId, productName, totalQuantity, totalRevenue] rows, aggregated
    // across all variants (colors/sizes) of the same product, best sellers first
    @Query("""
            SELECT oi.variant.product.id, oi.productNameSnapshot, SUM(oi.quantity), SUM(oi.subtotal)
            FROM OrderItem oi
            WHERE oi.order.status IN ('CONFIRMED','SHIPPED','DELIVERED')
            AND oi.order.placedAt BETWEEN :from AND :to
            GROUP BY oi.variant.product.id, oi.productNameSnapshot
            ORDER BY SUM(oi.quantity) DESC
            """)
    List<Object[]> findTopProducts(@Param("from") LocalDateTime from,
                                    @Param("to") LocalDateTime to,
                                    Pageable pageable);

    // returns [variantId, productName, color, size, totalQuantity, totalRevenue] rows -
    // useful when you need "which size/color sells best", not just which design
    @Query("""
            SELECT oi.variant.id, oi.productNameSnapshot, oi.colorSnapshot, oi.sizeSnapshot,
                   SUM(oi.quantity), SUM(oi.subtotal)
            FROM OrderItem oi
            WHERE oi.order.status IN ('CONFIRMED','SHIPPED','DELIVERED')
            AND oi.order.placedAt BETWEEN :from AND :to
            GROUP BY oi.variant.id, oi.productNameSnapshot, oi.colorSnapshot, oi.sizeSnapshot
            ORDER BY SUM(oi.quantity) DESC
            """)
    List<Object[]> findTopVariants(@Param("from") LocalDateTime from,
                                    @Param("to") LocalDateTime to,
                                    Pageable pageable);
}
