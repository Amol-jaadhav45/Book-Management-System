package com.bookstore.controller;

import com.bookstore.model.User;
import com.bookstore.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

/**
 * 🔐 AuthController
 * Handles user registration and current user info.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AuthController {

    private final UserService userService;
    private final AuthenticationManager authenticationManager;

    /** POST /api/auth/register — Register a new customer */
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Map<String, String> payload) {
        try {
            User user = User.builder()
                .firstName(payload.get("firstName"))
                .lastName(payload.get("lastName"))
                .email(payload.get("email"))
                .password(payload.get("password"))
                .phone(payload.get("phone"))
                .build();
            User saved = userService.register(user);
            return ResponseEntity.ok(Map.of(
                "message", "Registration successful! Please login.",
                "email", saved.getEmail(),
                "name", saved.getFullName()
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /** GET /api/auth/me — Get current logged-in user info */
    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(401).body(Map.of("error", "Not logged in"));
        }
        String email = authentication.getName();
        return userService.findByEmail(email).map(user -> ResponseEntity.ok(Map.of(
            "id", user.getId(),
            "name", user.getFullName(),
            "email", user.getEmail(),
            "role", user.getRole(),
            "phone", user.getPhone() != null ? user.getPhone() : ""
        ))).orElse(ResponseEntity.notFound().build());
    }
}
