package com.bookstore.service;

import com.bookstore.jdbc.OrderJdbcDao;
import com.bookstore.model.Order;
import com.bookstore.model.User;
import com.bookstore.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * OrderService
 * Uses OrderJdbcDao for explicit ACID JDBC transactions on order placement
 * and OrderRepository for status updates and analytics queries.
 */
@Service
@Transactional
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderJdbcDao orderJdbcDao;

    public OrderService(OrderRepository orderRepository, OrderJdbcDao orderJdbcDao) {
        this.orderRepository = orderRepository;
        this.orderJdbcDao = orderJdbcDao;
    }

    public Map<String, Object> placeOrder(User user,
                                          Order.PaymentMethod paymentMethod,
                                          String couponCode,
                                          String notes) {
        return orderJdbcDao.placeOrderAcidTransaction(user.getId(), paymentMethod, couponCode, notes);
    }

    public List<Map<String, Object>> getUserOrders(Long userId) {
        return orderJdbcDao.findOrdersForUser(userId);
    }

    public Optional<Order> findByOrderNumber(String orderNumber) {
        return orderRepository.findByOrderNumber(orderNumber);
    }

    public Optional<Order> findById(Long id) {
        return orderRepository.findById(id);
    }

    public Order updateStatus(Long orderId, Order.OrderStatus newStatus) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));
        order.setStatus(newStatus);
        if (newStatus == Order.OrderStatus.DELIVERED) {
            order.setDeliveredAt(LocalDateTime.now());
            order.setPaymentStatus(Order.PaymentStatus.PAID);
        }
        return orderRepository.save(order);
    }

    public Order cancelOrder(Long orderId) {
        return updateStatus(orderId, Order.OrderStatus.CANCELLED);
    }

    public BigDecimal getTotalRevenue() {
        return orderRepository.getTotalRevenue();
    }
}
