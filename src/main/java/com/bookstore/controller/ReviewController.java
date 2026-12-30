package com.bookstore.controller;

import com.bookstore.dao.ReviewJdbcDao;
import com.bookstore.model.Review;
import com.bookstore.model.User;
import com.bookstore.service.BookService;
import com.bookstore.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * ReviewController backed by pure JDBC (ReviewJdbcDao).
 */
@RestController
@RequestMapping("/api/books/{bookId}/reviews")
public class ReviewController {

    private final ReviewJdbcDao reviewJdbcDao;
    private final UserService userService;
    private final BookService bookService;

    public ReviewController(ReviewJdbcDao reviewJdbcDao,
                            UserService userService,
                            BookService bookService) {
        this.reviewJdbcDao = reviewJdbcDao;
        this.userService = userService;
        this.bookService = bookService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getReviews(@PathVariable Long bookId,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "10") int size) {
        List<Review> reviews = reviewJdbcDao.findByBookId(bookId, page, size);
        long total = reviewJdbcDao.countByBookId(bookId);
        return ResponseEntity.ok(Map.of(
                "reviews", reviews,
                "totalElements", total,
                "totalPages", (total + size - 1) / size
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
        bookService.findById(bookId)
                .orElseThrow(() -> new RuntimeException("Book not found"));

        if (reviewJdbcDao.existsByUserIdAndBookId(user.getId(), bookId)) {
            return ResponseEntity.badRequest().body(Map.of("error", "You have already reviewed this book"));
        }

        int rating = Integer.parseInt(payload.getOrDefault("rating", 5).toString());
        String title = payload.getOrDefault("title", "Great Read").toString();
        String comment = payload.getOrDefault("comment", "").toString();

        Long id = reviewJdbcDao.insert(user.getId(), bookId, rating, title, comment);
        bookService.invalidateBookCache(bookId);

        return ResponseEntity.ok(Map.of("message", "Review submitted successfully!", "id", id));
    }

    @PostMapping("/{reviewId}/helpful")
    public ResponseEntity<?> markHelpful(@PathVariable Long bookId,
                                         @PathVariable Long reviewId,
                                         @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Login required to vote on reviews"));
        }
        int updated = reviewJdbcDao.incrementHelpfulCount(bookId, reviewId);
        return ResponseEntity.ok(Map.of("helpfulCount", updated));
    }
}
