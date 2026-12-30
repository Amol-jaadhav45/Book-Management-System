package com.bookstore.controller;

import com.bookstore.model.Book;
import com.bookstore.model.Review;
import com.bookstore.model.User;
import com.bookstore.repository.BookRepository;
import com.bookstore.repository.ReviewRepository;
import com.bookstore.service.BookService;
import com.bookstore.service.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ReviewController
 * Manages book customer reviews and triggers rating aggregation.
 */
@RestController
@RequestMapping("/api/books/{bookId}/reviews")
@CrossOrigin(origins = "*")
public class ReviewController {

    private final ReviewRepository reviewRepository;
    private final BookRepository bookRepository;
    private final UserService userService;
    private final BookService bookService;

    public ReviewController(ReviewRepository reviewRepository,
                            BookRepository bookRepository,
                            UserService userService,
                            BookService bookService) {
        this.reviewRepository = reviewRepository;
        this.bookRepository = bookRepository;
        this.userService = userService;
        this.bookService = bookService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getReviews(@PathVariable Long bookId,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "10") int size) {
        Page<Review> reviewPage = reviewRepository.findByBookIdOrderByCreatedAtDesc(bookId, PageRequest.of(page, size));
        List<Map<String, Object>> items = reviewPage.getContent().stream().map(r -> {
            Map<String, Object> dto = new LinkedHashMap<>();
            dto.put("id", r.getId());
            dto.put("rating", r.getRating());
            dto.put("title", r.getTitle());
            dto.put("comment", r.getComment());
            dto.put("verified", r.getVerified());
            dto.put("helpfulCount", r.getHelpfulCount());
            dto.put("createdAt", r.getCreatedAt());
            dto.put("authorName", r.getUser() != null ? r.getUser().getFullName() : "Reader");
            return dto;
        }).toList();

        return ResponseEntity.ok(Map.of(
                "reviews", items,
                "totalElements", reviewPage.getTotalElements(),
                "totalPages", reviewPage.getTotalPages()
        ));
    }

    @PostMapping
    public ResponseEntity<?> addReview(@PathVariable Long bookId,
                                       @AuthenticationPrincipal UserDetails userDetails,
                                       @RequestBody Map<String, Object> payload) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Login required to post a review"));
        }
        User user = userService.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new RuntimeException("Book not found"));

        if (reviewRepository.existsByUserIdAndBookId(user.getId(), bookId)) {
            return ResponseEntity.badRequest().body(Map.of("error", "You have already reviewed this book"));
        }

        int rating = Integer.parseInt(payload.getOrDefault("rating", 5).toString());
        String title = payload.getOrDefault("title", "Great Read").toString();
        String comment = payload.getOrDefault("comment", "").toString();

        Review review = Review.builder()
                .user(user)
                .book(book)
                .rating(rating)
                .title(title)
                .comment(comment)
                .verified(true)
                .build();

        Review saved = reviewRepository.save(review);
        bookService.updateBookRating(bookId);

        return ResponseEntity.ok(Map.of(
                "message", "Review submitted successfully!",
                "id", saved.getId()
        ));
    }
}
