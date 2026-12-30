package com.bookstore.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;

/**
 * CartItem Entity mapped to 'cart_items' table in MySQL.
 */
@Entity
@Table(name = "cart_items")
public class CartItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cart_id", nullable = false)
    private Cart cart;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(name = "quantity", nullable = false)
    private Integer quantity = 1;

    public CartItem() {
    }

    public BigDecimal getTotalPrice() {
        if (book == null || quantity == null) return BigDecimal.ZERO;
        return book.getEffectivePrice().multiply(BigDecimal.valueOf(quantity));
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private final CartItem item = new CartItem();

        public Builder id(Long id) { item.id = id; return this; }
        public Builder cart(Cart cart) { item.cart = cart; return this; }
        public Builder book(Book book) { item.book = book; return this; }
        public Builder quantity(Integer quantity) { item.quantity = quantity; return this; }

        public CartItem build() { return item; }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Cart getCart() { return cart; }
    public void setCart(Cart cart) { this.cart = cart; }

    public Book getBook() { return book; }
    public void setBook(Book book) { this.book = book; }

    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
}
