package com.bookstore.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 📖 Book Entity
 * Maps to the 'books' table in the database.
 * Each field here becomes a column in the database.
 */
@Entity
@Table(name = "books")
@Data                    // Lombok: auto-generates getters, setters, toString
@NoArgsConstructor       // Lombok: generates empty constructor
@AllArgsConstructor      // Lombok: generates constructor with all fields
@Builder                 // Lombok: enables builder pattern (Book.builder().title("...").build())
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // Auto-increment ID
    private Long id;

    @NotBlank(message = "Title is required")
    @Column(nullable = false)
    private String title;

    @NotBlank(message = "Author is required")
    @Column(nullable = false)
    private String author;

    @Column(unique = true)
    private String isbn;            // International Standard Book Number

    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.0", message = "Price must be positive")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    private BigDecimal discountedPrice;  // Sale/discounted price

    @Column(nullable = false)
    private Integer stockQuantity = 0;   // How many copies available

    @Column(columnDefinition = "TEXT")
    private String description;          // Book description/synopsis

    private String genre;                // Fiction, Non-Fiction, Science, etc.

    private String language;             // English, Hindi, etc.

    private Integer pages;               // Number of pages

    private String publisher;

    private LocalDate publishedDate;

    private String coverImageUrl;        // URL of book cover image

    @Column(nullable = false)
    private Double rating = 0.0;         // Average customer rating (0-5)

    @Column(nullable = false)
    private Integer reviewCount = 0;     // Total number of reviews

    @Column(nullable = false)
    private Integer soldCount = 0;       // Total copies sold (for bestseller ranking)

    @Column(nullable = false)
    private Boolean featured = false;    // Show on homepage featured section?

    @Column(nullable = false)
    private Boolean active = true;       // Is book available for sale?

    @Column(nullable = false)
    private Boolean newArrival = false;  // Mark as new arrival

    @Column(nullable = false)
    private Boolean bestSeller = false;  // Mark as bestseller

    @Column(updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    // ────── Lifecycle hooks ──────

    @PrePersist  // Called automatically before saving to DB
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate   // Called automatically before updating in DB
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    // ────── Helper methods ──────

    /** Returns the effective price (discounted if available, else regular) */
    public BigDecimal getEffectivePrice() {
        if (discountedPrice != null && discountedPrice.compareTo(BigDecimal.ZERO) > 0) {
            return discountedPrice;
        }
        return price;
    }

    /** Returns discount percentage */
    public Integer getDiscountPercentage() {
        if (discountedPrice != null && discountedPrice.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal discount = price.subtract(discountedPrice);
            return discount.multiply(BigDecimal.valueOf(100))
                          .divide(price, 0, java.math.RoundingMode.HALF_UP)
                          .intValue();
        }
        return 0;
    }

    /** Checks if book is in stock */
    public Boolean isInStock() {
        return stockQuantity > 0;
    }
}
