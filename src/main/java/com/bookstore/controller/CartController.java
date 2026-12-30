package com.bookstore.controller;

import com.bookstore.model.Cart;
import com.bookstore.model.User;
import com.bookstore.service.CartService;
import com.bookstore.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * CartController
 * REST API for persistent shopping cart operations.
 */
@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;
    private final UserService userService;

    public CartController(CartService cartService, UserService userService) {
        this.cartService = cartService;
        this.userService = userService;
    }

    private User getCurrentUser(UserDetails userDetails) {
        return userService.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    @GetMapping
    public ResponseEntity<?> getCart(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        User user = getCurrentUser(userDetails);
        Cart cart = cartService.getOrCreateCart(user);
        return ResponseEntity.ok(Map.of(
                "items", cart.getCartItems(),
                "totalItems", cart.getTotalItems(),
                "totalPrice", cart.getTotalPrice()
        ));
    }

    @PostMapping("/add")
    public ResponseEntity<?> addToCart(@AuthenticationPrincipal UserDetails userDetails,
                                       @RequestBody Map<String, Object> payload) {
        if (userDetails == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        User user = getCurrentUser(userDetails);
        Long bookId = Long.valueOf(payload.get("bookId").toString());
        int quantity = Integer.parseInt(payload.getOrDefault("quantity", 1).toString());
        Cart cart = cartService.addToCart(user, bookId, quantity);
        return ResponseEntity.ok(Map.of(
                "message", "Added to cart",
                "totalItems", cart.getTotalItems(),
                "totalPrice", cart.getTotalPrice()
        ));
    }

    @PutMapping("/update")
    public ResponseEntity<?> updateCart(@AuthenticationPrincipal UserDetails userDetails,
                                        @RequestBody Map<String, Object> payload) {
        if (userDetails == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        User user = getCurrentUser(userDetails);
        Long bookId = Long.valueOf(payload.get("bookId").toString());
        int quantity = Integer.parseInt(payload.get("quantity").toString());
        Cart cart = cartService.updateQuantity(user, bookId, quantity);
        return ResponseEntity.ok(Map.of(
                "message", "Cart updated",
                "totalItems", cart.getTotalItems(),
                "totalPrice", cart.getTotalPrice()
        ));
    }

    @DeleteMapping("/remove/{bookId}")
    public ResponseEntity<?> removeFromCart(@AuthenticationPrincipal UserDetails userDetails,
                                            @PathVariable Long bookId) {
        if (userDetails == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        User user = getCurrentUser(userDetails);
        Cart cart = cartService.removeFromCart(user, bookId);
        return ResponseEntity.ok(Map.of(
                "message", "Removed from cart",
                "totalItems", cart.getTotalItems()
        ));
    }

    @DeleteMapping("/clear")
    public ResponseEntity<?> clearCart(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        cartService.clearCart(getCurrentUser(userDetails));
        return ResponseEntity.ok(Map.of("message", "Cart cleared"));
    }
}
