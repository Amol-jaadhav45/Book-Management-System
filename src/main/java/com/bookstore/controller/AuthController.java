package com.bookstore.controller;

import com.bookstore.model.User;
import com.bookstore.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AuthController
 * Handles registration, JSON login, profile updates, and current user inspection.
 */
@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {

    private final UserService userService;
    private final AuthenticationManager authenticationManager;

    public AuthController(UserService userService, AuthenticationManager authenticationManager) {
        this.userService = userService;
        this.authenticationManager = authenticationManager;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Map<String, String> payload) {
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
                "id", saved.getId(),
                "email", saved.getEmail(),
                "name", saved.getFullName(),
                "role", saved.getRole()
        ));
    }

    @PostMapping("/login-json")
    public ResponseEntity<?> loginJson(@RequestBody Map<String, String> payload, HttpServletRequest request) {
        String email = payload.get("email");
        String password = payload.get("password");

        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, password)
        );
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);

        HttpSession session = request.getSession(true);
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);

        User user = userService.findByEmail(email).orElseThrow();
        user.setLastLogin(LocalDateTime.now());
        userService.updateProfile(user);

        return ResponseEntity.ok(buildUserDto(user));
    }

    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            return ResponseEntity.status(401).body(Map.of("error", "Not logged in"));
        }
        String email = authentication.getName();
        return userService.findByEmail(email)
                .map(user -> ResponseEntity.ok(buildUserDto(user)))
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/profile")
    public ResponseEntity<?> updateProfile(Authentication authentication, @RequestBody Map<String, String> payload) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(401).body(Map.of("error", "Not logged in"));
        }
        User user = userService.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (payload.containsKey("firstName") && !payload.get("firstName").isBlank()) {
            user.setFirstName(payload.get("firstName").trim());
        }
        if (payload.containsKey("lastName") && !payload.get("lastName").isBlank()) {
            user.setLastName(payload.get("lastName").trim());
        }
        if (payload.containsKey("phone")) {
            user.setPhone(payload.get("phone"));
        }
        User updated = userService.updateProfile(user);
        return ResponseEntity.ok(buildUserDto(updated));
    }

    private Map<String, Object> buildUserDto(User user) {
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", user.getId());
        dto.put("firstName", user.getFirstName());
        dto.put("lastName", user.getLastName());
        dto.put("name", user.getFullName());
        dto.put("email", user.getEmail());
        dto.put("role", user.getRole());
        dto.put("phone", user.getPhone() != null ? user.getPhone() : "");
        dto.put("createdAt", user.getCreatedAt());
        return dto;
    }
}
