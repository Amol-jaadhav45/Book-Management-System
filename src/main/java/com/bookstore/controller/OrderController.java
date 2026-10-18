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
 * 📦 OrderController
 * REST API for placing and viewing orders.
 */
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final UserService userService;

    private User getCurrentUser(UserDetails ud) {
        return userService.findByEmail(ud.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    /** POST /api/orders/place — Place order from cart */
    @PostMapping("/place")
    public ResponseEntity<?> placeOrder(@AuthenticationPrincipal UserDetails userDetails,
                                         @RequestBody Map<String, Object> payload) {
        if (userDetails == null) return ResponseEntity.status(401).body("Login required");
        try {
            User user = getCurrentUser(userDetails);
            String paymentMethodStr = payload.getOrDefault("paymentMethod", "CASH_ON_DELIVERY").toString();
            String couponCode = payload.getOrDefault("couponCode", "").toString();
            Order.PaymentMethod paymentMethod = Order.PaymentMethod.valueOf(paymentMethodStr);
            Order order = orderService.placeOrder(user, null, paymentMethod, couponCode);
            return ResponseEntity.ok(Map.of(
                "message", "Order placed successfully!",
                "orderNumber", order.getOrderNumber(),
                "totalAmount", order.getTotalAmount(),
                "status", order.getStatus()
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /** GET /api/orders/{id} — Get order by ID */
    @GetMapping("/{id}")
    public ResponseEntity<?> getOrder(@PathVariable Long id,
                                       @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body("Login required");
        return orderService.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** GET /api/orders/number/{orderNumber} — Get by order number */
    @GetMapping("/number/{orderNumber}")
    public ResponseEntity<?> getByOrderNumber(@PathVariable String orderNumber) {
        return orderService.findByOrderNumber(orderNumber)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** PUT /api/orders/{id}/cancel — Cancel order */
    @PutMapping("/{id}/cancel")
    public ResponseEntity<?> cancelOrder(@PathVariable Long id,
                                          @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body("Login required");
        Order cancelled = orderService.cancelOrder(id);
        return ResponseEntity.ok(Map.of("message", "Order cancelled", "status", cancelled.getStatus()));
    }

    /** PUT /api/admin/orders/{id}/status — Update order status (Admin) */
    @PutMapping("/admin/{id}/status")
    public ResponseEntity<?> updateStatus(@PathVariable Long id,
                                           @RequestBody Map<String, String> payload) {
        Order.OrderStatus status = Order.OrderStatus.valueOf(payload.get("status"));
        Order updated = orderService.updateStatus(id, status);
        return ResponseEntity.ok(Map.of("message", "Status updated", "status", updated.getStatus()));
    }
}
