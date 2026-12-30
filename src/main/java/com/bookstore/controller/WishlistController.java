package com.bookstore.controller;

import com.bookstore.model.Book;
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
 * WishlistController
 * Persists user wishlist items in the 'user_wishlist' M:N table in MySQL.
 */
@RestController
@RequestMapping("/api/wishlist")
public class WishlistController {

    private final UserService userService;
    private final BookService bookService;

    public WishlistController(UserService userService, BookService bookService) {
        this.userService = userService;
        this.bookService = bookService;
    }

    @GetMapping
    public ResponseEntity<?> getWishlist(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        User user = userService.findByEmail(userDetails.getUsername()).orElseThrow();
        List<Book> books = userService.getWishlist(user.getId());
        return ResponseEntity.ok(Map.of("books", books, "count", books.size()));
    }

    @PostMapping("/toggle/{bookId}")
    public ResponseEntity<?> toggleWishlist(@AuthenticationPrincipal UserDetails userDetails,
                                            @PathVariable Long bookId) {
        if (userDetails == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        User user = userService.findByEmail(userDetails.getUsername()).orElseThrow();
        Book book = bookService.findById(bookId)
                .orElseThrow(() -> new RuntimeException("Book not found"));
        boolean added = userService.toggleWishlist(user.getId(), book);
        return ResponseEntity.ok(Map.of(
                "added", added,
                "message", added ? "Added to wishlist" : "Removed from wishlist"
        ));
    }
}
