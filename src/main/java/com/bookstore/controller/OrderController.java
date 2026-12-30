package com.bookstore.controller;

import com.bookstore.model.Order;
import com.bookstore.model.User;
import com.bookstore.service.OrderService;
import com.bookstore.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * OrderController
 * REST API for ACID JDBC checkout and order history/tracking.
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final UserService userService;

    public OrderController(OrderService orderService, UserService userService) {
        this.orderService = orderService;
        this.userService = userService;
    }

    private User getCurrentUser(UserDetails ud) {
        return userService.findByEmail(ud.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    @PostMapping("/place")
    public ResponseEntity<?> placeOrder(@AuthenticationPrincipal UserDetails userDetails,
                                        @RequestBody Map<String, Object> payload) {
        if (userDetails == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        User user = getCurrentUser(userDetails);
        String paymentMethodStr = payload.getOrDefault("paymentMethod", "CASH_ON_DELIVERY").toString();
        Object couponObj = payload.get("couponCode");
        String couponCode = couponObj != null ? couponObj.toString() : null;
        Object notesObj = payload.get("notes");
        String notes = notesObj != null ? notesObj.toString() : null;

        Order.PaymentMethod paymentMethod = Order.PaymentMethod.valueOf(paymentMethodStr);
        Map<String, Object> placed = orderService.placeOrder(user, paymentMethod, couponCode, notes);
        placed.put("message", "Order placed successfully!");
        return ResponseEntity.ok(placed);
    }

    @GetMapping("/my-orders")
    public ResponseEntity<?> getMyOrders(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        User user = getCurrentUser(userDetails);
        List<Map<String, Object>> orders = orderService.getUserOrders(user.getId());
        return ResponseEntity.ok(Map.of("orders", orders, "count", orders.size(), "source", "JAVA_JDBC"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getOrder(@PathVariable Long id,
                                      @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        return orderService.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/number/{orderNumber}")
    public ResponseEntity<?> getByOrderNumber(@PathVariable String orderNumber) {
        return orderService.findByOrderNumber(orderNumber)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<?> cancelOrder(@PathVariable Long id,
                                         @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        Order cancelled = orderService.cancelOrder(id);
        return ResponseEntity.ok(Map.of("message", "Order cancelled", "status", cancelled.getStatus()));
    }
}
