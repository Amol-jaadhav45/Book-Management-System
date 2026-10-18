package com.bookstore.model;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;

/**
 * 🧺 CartItem Entity
 * One book entry inside a cart.
 */
@Entity
@Table(name = "cart_items")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CartItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cart_id", nullable = false)
    @ToString.Exclude
    private Cart cart;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "book_id", nullable = false)
    @ToString.Exclude
    private Book book;

    @Column(nullable = false)
    private Integer quantity = 1;

    /** Total price for this cart line */
    public BigDecimal getTotalPrice() {
        return book.getEffectivePrice().multiply(BigDecimal.valueOf(quantity));
    }
}
