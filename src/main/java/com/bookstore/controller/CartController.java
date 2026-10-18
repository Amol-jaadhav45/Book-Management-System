package com.bookstore.controller;

import com.bookstore.model.*;
import com.bookstore.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 🛍️ CartController
 * REST API for shopping cart — add, update, remove, view cart.
 * All endpoints require the user to be logged in.
 */
@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;
    private final UserService userService;

    private User getCurrentUser(UserDetails userDetails) {
        return userService.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    /** GET /api/cart — View current cart */
    @GetMapping
    public ResponseEntity<?> getCart(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body("Login required");
        User user = getCurrentUser(userDetails);
        Cart cart = cartService.getOrCreateCart(user);
        return ResponseEntity.ok(Map.of(
            "items", cart.getCartItems(),
            "totalItems", cart.getTotalItems(),
            "totalPrice", cart.getTotalPrice()
        ));
    }

    /** POST /api/cart/add — Add book to cart */
    @PostMapping("/add")
    public ResponseEntity<?> addToCart(@AuthenticationPrincipal UserDetails userDetails,
                                        @RequestBody Map<String, Object> payload) {
        if (userDetails == null) return ResponseEntity.status(401).body("Login required");
        User user = getCurrentUser(userDetails);
        Long bookId = Long.valueOf(payload.get("bookId").toString());
        int quantity = Integer.parseInt(payload.getOrDefault("quantity", 1).toString());
        Cart cart = cartService.addToCart(user, bookId, quantity);
        return ResponseEntity.ok(Map.of("message", "Added to cart", "totalItems", cart.getTotalItems()));
    }

    /** PUT /api/cart/update — Update item quantity */
    @PutMapping("/update")
    public ResponseEntity<?> updateCart(@AuthenticationPrincipal UserDetails userDetails,
                                         @RequestBody Map<String, Object> payload) {
        if (userDetails == null) return ResponseEntity.status(401).body("Login required");
        User user = getCurrentUser(userDetails);
        Long bookId = Long.valueOf(payload.get("bookId").toString());
        int quantity = Integer.parseInt(payload.get("quantity").toString());
        Cart cart = cartService.updateQuantity(user, bookId, quantity);
        return ResponseEntity.ok(Map.of("message", "Cart updated", "totalPrice", cart.getTotalPrice()));
    }

    /** DELETE /api/cart/remove/{bookId} — Remove from cart */
    @DeleteMapping("/remove/{bookId}")
    public ResponseEntity<?> removeFromCart(@AuthenticationPrincipal UserDetails userDetails,
                                             @PathVariable Long bookId) {
        if (userDetails == null) return ResponseEntity.status(401).body("Login required");
        User user = getCurrentUser(userDetails);
        Cart cart = cartService.removeFromCart(user, bookId);
        return ResponseEntity.ok(Map.of("message", "Removed", "totalItems", cart.getTotalItems()));
    }

    /** DELETE /api/cart/clear — Clear entire cart */
    @DeleteMapping("/clear")
    public ResponseEntity<?> clearCart(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body("Login required");
        cartService.clearCart(getCurrentUser(userDetails));
        return ResponseEntity.ok(Map.of("message", "Cart cleared"));
    }
}
