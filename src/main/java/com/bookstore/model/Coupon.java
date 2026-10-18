package com.bookstore.model;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 🎟️ Coupon Entity
 * Discount coupons that customers can apply at checkout.
 *
 * Example:
 *   Code: SAVE20  → 20% off on orders above ₹500
 *   Code: FLAT100 → Flat ₹100 off
 */
@Entity
@Table(name = "coupons")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Coupon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String code;             // e.g. "SAVE20"

    private String description;      // "Get 20% off on orders above ₹500"

    @Enumerated(EnumType.STRING)
    private DiscountType discountType; // PERCENTAGE or FIXED_AMOUNT

    @Column(precision = 10, scale = 2)
    private BigDecimal discountValue; // 20 (for 20%) or 100 (for ₹100 flat)

    @Column(precision = 10, scale = 2)
    private BigDecimal minimumOrderAmount; // Minimum cart total to apply coupon

    @Column(precision = 10, scale = 2)
    private BigDecimal maximumDiscount;   // Cap on discount (e.g., max ₹500 off)

    @Column(nullable = false)
    private Integer usageLimit;       // Total times this coupon can be used

    @Column(nullable = false)
    private Integer usedCount = 0;    // Times it has been used

    private Integer perUserLimit = 1; // Max times one user can use this coupon

    @Column(nullable = false)
    private Boolean active = true;

    private LocalDateTime validFrom;
    private LocalDateTime validUntil;

    @Column(updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    /** Check if coupon is still usable */
    public boolean isValid() {
        LocalDateTime now = LocalDateTime.now();
        return active
            && usedCount < usageLimit
            && (validFrom == null || now.isAfter(validFrom))
            && (validUntil == null || now.isBefore(validUntil));
    }

    public enum DiscountType {
        PERCENTAGE, FIXED_AMOUNT
    }
}
