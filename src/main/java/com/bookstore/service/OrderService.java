package com.bookstore.service;

import com.bookstore.dao.OrderJdbcDao;
import com.bookstore.model.Order;
import com.bookstore.model.User;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * OrderService handling transactional order placement, history, and safe cancellations.
 */
@Service
public class OrderService {

    private final OrderJdbcDao orderJdbcDao;
    private final BookService bookService;

    public OrderService(OrderJdbcDao orderJdbcDao, BookService bookService) {
        this.orderJdbcDao = orderJdbcDao;
        this.bookService = bookService;
    }

    public Map<String, Object> placeOrder(User user,
                                          Order.PaymentMethod paymentMethod,
                                          String couponCode,
                                          String shippingAddress,
                                          String notes) {
        Map<String, Object> placed = orderJdbcDao.placeOrderAcidTransaction(
                user.getId(), paymentMethod, couponCode, shippingAddress, notes);
        bookService.refreshDsaIndexes();
        return placed;
    }

    public List<Map<String, Object>> getUserOrders(Long userId) {
        return orderJdbcDao.findOrdersForUser(userId);
    }

    public List<Map<String, Object>> getAllOrdersForAdmin() {
        return orderJdbcDao.findAllOrdersForAdmin();
    }

    public Optional<Map<String, Object>> findById(Long id) {
        return Optional.ofNullable(orderJdbcDao.findById(id));
    }

    public Optional<Map<String, Object>> findByOrderNumber(String orderNumber) {
        return Optional.ofNullable(orderJdbcDao.findByOrderNumber(orderNumber));
    }

    public Order.OrderStatus updateStatus(Long orderId, Order.OrderStatus newStatus) {
        return orderJdbcDao.updateStatus(orderId, newStatus);
    }

    public Order.OrderStatus cancelOrder(Long orderId, Long actorUserId, boolean isAdmin) {
        Order.OrderStatus cancelled = orderJdbcDao.cancelOrderAtomically(orderId, actorUserId, isAdmin);
        bookService.refreshDsaIndexes();
        return cancelled;
    }

    public Order.OrderStatus returnOrder(Long orderId, Long actorUserId, boolean isAdmin) {
        Order.OrderStatus returned = orderJdbcDao.returnOrderAtomically(orderId, actorUserId, isAdmin);
        bookService.refreshDsaIndexes();
        return returned;
    }
}
