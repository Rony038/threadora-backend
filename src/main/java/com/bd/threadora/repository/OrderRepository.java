package com.bd.threadora.repository;

import com.bd.threadora.entity.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByOrderNumber(String orderNumber);

    Page<Order> findByUserIdOrderByPlacedAtDesc(Long userId, Pageable pageable);

    @Query("""
            SELECT o FROM Order o
            WHERE (:status IS NULL OR o.status = :status)
            ORDER BY o.placedAt DESC
            """)
    Page<Order> searchAdmin(@Param("status") String status, Pageable pageable);

    // [orderCount, totalRevenue] - only counts orders that actually went through
    @Query("""
            SELECT COUNT(o), COALESCE(SUM(o.total), 0)
            FROM Order o
            WHERE o.status IN ('CONFIRMED','SHIPPED','DELIVERED')
            AND o.placedAt BETWEEN :from AND :to
            """)
    Object[] getOrderCountAndRevenue(@Param("from") java.time.LocalDateTime from,
                                      @Param("to") java.time.LocalDateTime to);

    // [day, orderCount, revenue] rows, one per calendar day - powers the admin revenue chart
    @Query(value = """
            SELECT DATE(o.placed_at) AS day, COUNT(*) AS order_count, SUM(o.total) AS revenue
            FROM orders o
            WHERE o.status IN ('CONFIRMED','SHIPPED','DELIVERED')
            AND o.placed_at BETWEEN :from AND :to
            GROUP BY DATE(o.placed_at)
            ORDER BY day
            """, nativeQuery = true)
    List<Object[]> getDailySales(@Param("from") java.time.LocalDateTime from,
                                  @Param("to") java.time.LocalDateTime to);
}
