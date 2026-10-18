package com.bookstore.service;

import com.bookstore.model.*;
import com.bookstore.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 📦 OrderService
 * Handles placing orders, tracking status, and cancellations.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartService cartService;
    private final BookService bookService;
    private final CouponRepository couponRepository;

    /**
     * Place a new order from user's cart.
     * Steps:
     * 1. Get user's cart items
     * 2. Apply coupon (if any)
     * 3. Calculate total
     * 4. Reduce book stock
     * 5. Save order
     * 6. Clear cart
     */
    public Order placeOrder(User user, Address shippingAddress,
                            Order.PaymentMethod paymentMethod,
                            String couponCode) {

        Cart cart = cartService.getOrCreateCart(user);
        if (cart.isEmpty()) {
            throw new RuntimeException("Cart is empty. Add books first.");
        }

        // ── Calculate amounts ──
        BigDecimal subtotal = cart.getTotalPrice();
        BigDecimal shippingCharge = subtotal.compareTo(BigDecimal.valueOf(499)) >= 0
                ? BigDecimal.ZERO : BigDecimal.valueOf(49); // Free shipping above ₹499
        BigDecimal taxAmount = subtotal.multiply(BigDecimal.valueOf(0.05)); // 5% GST
        BigDecimal discountAmount = BigDecimal.ZERO;

        // ── Apply coupon ──
        if (couponCode != null && !couponCode.isBlank()) {
            Optional<Coupon> couponOpt = couponRepository.findByCode(couponCode.toUpperCase());
            if (couponOpt.isPresent() && couponOpt.get().isValid()) {
                Coupon coupon = couponOpt.get();
                if (subtotal.compareTo(coupon.getMinimumOrderAmount()) >= 0) {
                    if (coupon.getDiscountType() == Coupon.DiscountType.PERCENTAGE) {
                        discountAmount = subtotal.multiply(coupon.getDiscountValue())
                                                 .divide(BigDecimal.valueOf(100));
                    } else {
                        discountAmount = coupon.getDiscountValue();
                    }
                    // Cap maximum discount
                    if (coupon.getMaximumDiscount() != null &&
                        discountAmount.compareTo(coupon.getMaximumDiscount()) > 0) {
                        discountAmount = coupon.getMaximumDiscount();
                    }
                    coupon.setUsedCount(coupon.getUsedCount() + 1);
                    couponRepository.save(coupon);
                }
            }
        }

        BigDecimal totalAmount = subtotal.add(shippingCharge).add(taxAmount).subtract(discountAmount);

        // ── Build order items from cart ──
        List<OrderItem> orderItems = new ArrayList<>();
        for (CartItem cartItem : cart.getCartItems()) {
            bookService.reduceStock(cartItem.getBook().getId(), cartItem.getQuantity());
            OrderItem item = OrderItem.builder()
                    .book(cartItem.getBook())
                    .quantity(cartItem.getQuantity())
                    .unitPrice(cartItem.getBook().getPrice())
                    .discountedPrice(cartItem.getBook().getDiscountedPrice())
                    .totalPrice(cartItem.getTotalPrice())
                    .build();
            orderItems.add(item);
        }

        // ── Build and save Order ──
        Order order = Order.builder()
                .orderNumber(generateOrderNumber())
                .user(user)
                .orderItems(orderItems)
                .shippingAddress(shippingAddress)
                .subtotal(subtotal)
                .shippingCharge(shippingCharge)
                .taxAmount(taxAmount)
                .discountAmount(discountAmount)
                .totalAmount(totalAmount)
                .paymentMethod(paymentMethod)
                .couponCode(couponCode)
                .status(Order.OrderStatus.CONFIRMED)
                .paymentStatus(paymentMethod == Order.PaymentMethod.CASH_ON_DELIVERY
                        ? Order.PaymentStatus.PENDING : Order.PaymentStatus.PAID)
                .estimatedDelivery(LocalDateTime.now().plusDays(5))
                .build();

        orderItems.forEach(item -> item.setOrder(order));
        Order savedOrder = orderRepository.save(order);

        // ── Clear cart after placing order ──
        cartService.clearCart(user);

        return savedOrder;
    }

    public Optional<Order> findByOrderNumber(String orderNumber) {
        return orderRepository.findByOrderNumber(orderNumber);
    }

    public Optional<Order> findById(Long id) {
        return orderRepository.findById(id);
    }

    /** Update order status (admin action) */
    public Order updateStatus(Long orderId, Order.OrderStatus newStatus) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));
        order.setStatus(newStatus);
        if (newStatus == Order.OrderStatus.DELIVERED) {
            order.setDeliveredAt(LocalDateTime.now());
        }
        return orderRepository.save(order);
    }

    /** Cancel an order */
    public Order cancelOrder(Long orderId) {
        return updateStatus(orderId, Order.OrderStatus.CANCELLED);
    }

    private String generateOrderNumber() {
        return "ORD-" + System.currentTimeMillis() + "-" +
               UUID.randomUUID().toString().substring(0, 4).toUpperCase();
    }

    public BigDecimal getTotalRevenue() {
        return orderRepository.getTotalRevenue();
    }
}
