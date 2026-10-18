package com.bookstore.repository;

import com.bookstore.model.Order;
import com.bookstore.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** 🛒 OrderRepository */
@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {
    // All orders for a user, newest first
    Page<Order> findByUserOrderByOrderedAtDesc(User user, Pageable pageable);

    // Find order by order number
    Optional<Order> findByOrderNumber(String orderNumber);

    // Find orders by status
    List<Order> findByStatus(Order.OrderStatus status);

    // Count total orders
    Long countByStatus(Order.OrderStatus status);

    // Revenue analytics: total revenue
    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE o.paymentStatus = 'PAID'")
    BigDecimal getTotalRevenue();

    // Monthly revenue
    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE " +
           "MONTH(o.orderedAt) = MONTH(CURRENT_DATE) AND YEAR(o.orderedAt) = YEAR(CURRENT_DATE) " +
           "AND o.paymentStatus = 'PAID'")
    BigDecimal getMonthlyRevenue();
}
