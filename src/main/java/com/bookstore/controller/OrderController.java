package com.bookstore.controller;

import com.bookstore.model.Order;
import com.bookstore.model.User;
import com.bookstore.service.OrderService;
import com.bookstore.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * OrderController
 * REST API for transactional checkout, ownership-verified order tracking, and cancellation.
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
        String couponCode = payload.get("couponCode") != null ? payload.get("couponCode").toString() : null;
        String shippingAddress = payload.get("shippingAddress") != null ? payload.get("shippingAddress").toString() : null;
        String notes = payload.get("notes") != null ? payload.get("notes").toString() : null;

        Order.PaymentMethod paymentMethod = Order.PaymentMethod.valueOf(paymentMethodStr);
        Map<String, Object> placed = orderService.placeOrder(user, paymentMethod, couponCode, shippingAddress, notes);
        placed.put("message", "Order placed successfully!");
        return ResponseEntity.ok(placed);
    }

    @GetMapping("/my-orders")
    public ResponseEntity<?> getMyOrders(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        User user = getCurrentUser(userDetails);
        List<Map<String, Object>> orders = orderService.getUserOrders(user.getId());
        return ResponseEntity.ok(Map.of("orders", orders, "count", orders.size()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getOrder(@PathVariable Long id,
                                      @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        User user = getCurrentUser(userDetails);
        Map<String, Object> order = orderService.findById(id).orElse(null);
        if (order == null) return ResponseEntity.notFound().build();
        assertOwnerOrAdmin(user, order);
        return ResponseEntity.ok(order);
    }

    @GetMapping("/number/{orderNumber}")
    public ResponseEntity<?> getByOrderNumber(@PathVariable String orderNumber,
                                              @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        User user = getCurrentUser(userDetails);
        Map<String, Object> order = orderService.findByOrderNumber(orderNumber).orElse(null);
        if (order == null) return ResponseEntity.notFound().build();
        assertOwnerOrAdmin(user, order);
        return ResponseEntity.ok(order);
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<?> cancelOrder(@PathVariable Long id,
                                         @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        User user = getCurrentUser(userDetails);
        Order.OrderStatus cancelled = orderService.cancelOrder(id, user.getId(), user.isAdmin());
        return ResponseEntity.ok(Map.of("message", "Order cancelled & stock restored", "status", cancelled));
    }

    @PutMapping("/{id}/return")
    public ResponseEntity<?> returnOrder(@PathVariable Long id,
                                         @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        User user = getCurrentUser(userDetails);
        Order.OrderStatus returned = orderService.returnOrder(id, user.getId(), user.isAdmin());
        return ResponseEntity.ok(Map.of("message", "Return initiated & refund marked", "status", returned));
    }

    private void assertOwnerOrAdmin(User user, Map<String, Object> order) {
        Object ownerObj = order.get("userId");
        long ownerId = ownerObj instanceof Number num ? num.longValue() : -1L;
        if (!user.isAdmin() && !user.getId().equals(ownerId)) {
            throw new AccessDeniedException("You do not have permission to view this order");
        }
    }
}
