package com.bookstore.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;

/**
 * OrderItem Entity mapped to 'order_items' table in MySQL.
 */
@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "unit_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "discounted_price", precision = 10, scale = 2)
    private BigDecimal discountedPrice;

    @Column(name = "total_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalPrice;

    public OrderItem() {
    }

    public BigDecimal calculateTotal() {
        BigDecimal effectivePrice = (discountedPrice != null && discountedPrice.compareTo(BigDecimal.ZERO) > 0)
                ? discountedPrice : unitPrice;
        return effectivePrice.multiply(BigDecimal.valueOf(quantity));
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private final OrderItem item = new OrderItem();

        public Builder id(Long id) { item.id = id; return this; }
        public Builder order(Order order) { item.order = order; return this; }
        public Builder book(Book book) { item.book = book; return this; }
        public Builder quantity(Integer quantity) { item.quantity = quantity; return this; }
        public Builder unitPrice(BigDecimal unitPrice) { item.unitPrice = unitPrice; return this; }
        public Builder discountedPrice(BigDecimal discountedPrice) { item.discountedPrice = discountedPrice; return this; }
        public Builder totalPrice(BigDecimal totalPrice) { item.totalPrice = totalPrice; return this; }

        public OrderItem build() { return item; }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Order getOrder() { return order; }
    public void setOrder(Order order) { this.order = order; }

    public Book getBook() { return book; }
    public void setBook(Book book) { this.book = book; }

    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }

    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

    public BigDecimal getDiscountedPrice() { return discountedPrice; }
    public void setDiscountedPrice(BigDecimal discountedPrice) { this.discountedPrice = discountedPrice; }

    public BigDecimal getTotalPrice() { return totalPrice; }
    public void setTotalPrice(BigDecimal totalPrice) { this.totalPrice = totalPrice; }
}
