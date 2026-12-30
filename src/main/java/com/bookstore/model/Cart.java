package com.bookstore.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure Java domain model for a shopping Cart (persisted via CartJdbcDao).
 */
public class Cart {

    private Long id;
    private Long userId;
    private List<CartItem> cartItems = new ArrayList<>();
    private LocalDateTime updatedAt;

    public Cart() {
    }

    public int getTotalItems() {
        if (cartItems == null) return 0;
        return cartItems.stream().mapToInt(item -> item.getQuantity() != null ? item.getQuantity() : 0).sum();
    }

    public BigDecimal getTotalPrice() {
        if (cartItems == null) return BigDecimal.ZERO;
        return cartItems.stream().map(CartItem::getTotalPrice).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public boolean isEmpty() {
        return cartItems == null || cartItems.isEmpty();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public List<CartItem> getCartItems() { return cartItems; }
    public void setCartItems(List<CartItem> cartItems) { this.cartItems = cartItems; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
