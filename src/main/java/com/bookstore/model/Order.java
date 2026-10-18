package com.bookstore.model;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 🛒 Order Entity
 * Represents a customer's placed order.
 * One order can contain many books (OrderItems).
 *
 * Order Status Flow:
 *   PENDING → CONFIRMED → PROCESSING → SHIPPED → DELIVERED
 *                                  ↘ CANCELLED
 */
@Entity
@Table(name = "orders")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String orderNumber;   // e.g. "ORD-2024-000123"

    // Many orders belong to one user
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @ToString.Exclude
    private User user;

    // One order has many items
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @ToString.Exclude
    private List<OrderItem> orderItems = new ArrayList<>();

    // Delivery address (snapshot at time of order)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "address_id")
    @ToString.Exclude
    private Address shippingAddress;

    // ────── Financial details ──────
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal subtotal;         // Before tax & shipping

    @Column(precision = 10, scale = 2)
    private BigDecimal shippingCharge;   // Delivery fee

    @Column(precision = 10, scale = 2)
    private BigDecimal taxAmount;        // GST/Tax

    @Column(precision = 10, scale = 2)
    private BigDecimal discountAmount;   // Coupon discount applied

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;      // Final amount paid

    // ────── Order status ──────
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status = OrderStatus.PENDING;

    // ────── Payment details ──────
    @Enumerated(EnumType.STRING)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    private String paymentTransactionId;

    // ────── Additional info ──────
    private String couponCode;           // Applied coupon code
    private String notes;                // Customer notes for order
    private LocalDateTime estimatedDelivery;

    @Column(updatable = false)
    private LocalDateTime orderedAt;

    private LocalDateTime updatedAt;
    private LocalDateTime deliveredAt;

    @PrePersist
    protected void onCreate() {
        orderedAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    // ────── Enums ──────

    public enum OrderStatus {
        PENDING, CONFIRMED, PROCESSING, SHIPPED, DELIVERED, CANCELLED, RETURNED
    }

    public enum PaymentMethod {
        CREDIT_CARD, DEBIT_CARD, NET_BANKING, UPI, CASH_ON_DELIVERY, WALLET
    }

    public enum PaymentStatus {
        PENDING, PAID, FAILED, REFUNDED
    }
}
