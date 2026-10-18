package com.bookstore.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import java.time.LocalDateTime;

/**
 * ⭐ Review Entity
 * Customer review and star rating for a book.
 */
@Entity
@Table(name = "reviews", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"user_id", "book_id"}) // One review per user per book
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @ToString.Exclude
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "book_id", nullable = false)
    @ToString.Exclude
    private Book book;

    @Min(1) @Max(5)
    @Column(nullable = false)
    private Integer rating;          // 1 to 5 stars

    @NotBlank
    private String title;            // Review headline

    @Column(columnDefinition = "TEXT")
    private String comment;          // Detailed review

    @Column(nullable = false)
    private Boolean verified = false; // Did this user actually buy this book?

    @Column(nullable = false)
    private Integer helpfulCount = 0; // How many found this review helpful?

    @Column(updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
