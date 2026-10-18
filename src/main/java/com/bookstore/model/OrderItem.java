package com.bookstore.model;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;

/**
 * 📦 OrderItem Entity
 * Represents one book line inside an Order.
 * Example: "Harry Potter x2 @ ₹499 each"
 */
@Entity
@Table(name = "order_items")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Many items belong to one order
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    @ToString.Exclude
    private Order order;

    // The book being ordered
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "book_id", nullable = false)
    @ToString.Exclude
    private Book book;

    @Column(nullable = false)
    private Integer quantity;   // How many copies ordered

    // Snapshot of price at time of order (price might change later)
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    @Column(precision = 10, scale = 2)
    private BigDecimal discountedPrice;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal totalPrice;   // unitPrice × quantity

    // ────── Helper method ──────

    /** Calculate total price for this item */
    public BigDecimal calculateTotal() {
        BigDecimal effectivePrice = (discountedPrice != null && discountedPrice.compareTo(BigDecimal.ZERO) > 0)
                ? discountedPrice : unitPrice;
        return effectivePrice.multiply(BigDecimal.valueOf(quantity));
    }
}
