package com.bookstore.model;

import java.math.BigDecimal;

/**
 * Pure Java domain model for a CartItem.
 */
public class CartItem {

    private Long id;
    private Book book;
    private Integer quantity = 1;

    public CartItem() {
    }

    public BigDecimal getTotalPrice() {
        if (book == null || quantity == null) return BigDecimal.ZERO;
        return book.getEffectivePrice().multiply(BigDecimal.valueOf(quantity));
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Book getBook() { return book; }
    public void setBook(Book book) { this.book = book; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
}
