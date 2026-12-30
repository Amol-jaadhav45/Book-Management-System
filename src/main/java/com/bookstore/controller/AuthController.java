package com.bookstore.controller;

import com.bookstore.config.CustomUserDetailsService;
import com.bookstore.model.User;
import com.bookstore.service.MfaOtpService;
import com.bookstore.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * AuthController
 * Handles registration, 2-Step Multi-Factor Authentication (Password + 6-digit OTP),
 * profile updates, MFA toggle, and password changes.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UserService userService;
    private final AuthenticationManager authenticationManager;
    private final MfaOtpService mfaOtpService;
    private final CustomUserDetailsService userDetailsService;

    public AuthController(UserService userService,
                          AuthenticationManager authenticationManager,
                          MfaOtpService mfaOtpService,
                          CustomUserDetailsService userDetailsService) {
        this.userService = userService;
        this.authenticationManager = authenticationManager;
        this.mfaOtpService = mfaOtpService;
        this.userDetailsService = userDetailsService;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Map<String, Object> payload) {
        String firstName = trimOrEmpty(payload.get("firstName"));
        String lastName = trimOrEmpty(payload.get("lastName"));
        String email = trimOrEmpty(payload.get("email")).toLowerCase();
        String password = payload.get("password") != null ? payload.get("password").toString() : "";
        String phone = trimOrEmpty(payload.get("phone"));
        String shippingAddress = trimOrEmpty(payload.get("shippingAddress"));
        boolean mfaEnabled = payload.get("mfaEnabled") == null || Boolean.parseBoolean(payload.get("mfaEnabled").toString());

        if (firstName.isEmpty() || lastName.isEmpty()) {
            throw new IllegalArgumentException("First name and last name are required");
        }
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new IllegalArgumentException("Valid email address is required");
        }
        if (password.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters long");
        }

        User user = User.builder()
                .firstName(firstName)
                .lastName(lastName)
                .email(email)
                .password(password)
                .phone(phone.isEmpty() ? null : phone)
                .shippingAddress(shippingAddress.isEmpty() ? null : shippingAddress)
                .mfaEnabled(mfaEnabled)
                .build();
        User saved = userService.register(user);
        return ResponseEntity.ok(Map.of(
                "message", "Registration successful! Please login.",
                "id", saved.getId(),
                "email", saved.getEmail(),
                "name", saved.getFullName(),
                "role", saved.getRole(),
                "mfaEnabled", Boolean.TRUE.equals(saved.getMfaEnabled())
        ));
    }

    @PostMapping("/login-json")
    public ResponseEntity<?> loginJson(@RequestBody Map<String, String> payload, HttpServletRequest request) {
        String email = trimOrEmpty(payload.get("email")).toLowerCase();
        String password = payload.get("password") != null ? payload.get("password") : "";

        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, password)
        );
        User user = userService.findByEmail(email).orElseThrow();

        // Step 2 MFA check: If MFA is enabled, issue a 6-digit OTP challenge instead of logging in directly
        if (Boolean.TRUE.equals(user.getMfaEnabled())) {
            SecurityContextHolder.clearContext();
            MfaOtpService.OtpChallenge challenge = mfaOtpService.createChallenge(user.getEmail());
            return ResponseEntity.ok(Map.of(
                    "mfaRequired", true,
                    "challengeId", challenge.challengeId(),
                    "email", user.getEmail(),
                    "expiresInSeconds", 300,
                    "demoOtp", challenge.otp(),
                    "message", "Enter the 6-digit verification code to complete login."
            ));
        }

        return completeSessionLogin(auth, user, request);
    }

    @PostMapping("/verify-mfa")
    public ResponseEntity<?> verifyMfa(@RequestBody Map<String, String> payload, HttpServletRequest request) {
        String challengeId = trimOrEmpty(payload.get("challengeId"));
        String otp = trimOrEmpty(payload.get("otp"));

        String verifiedEmail = mfaOtpService.verifyOtp(challengeId, otp);
        UserDetails userDetails = userDetailsService.loadUserByUsername(verifiedEmail);
        Authentication auth = new UsernamePasswordAuthenticationToken(
                userDetails, null, userDetails.getAuthorities());
        User user = userService.findByEmail(verifiedEmail).orElseThrow();
        return completeSessionLogin(auth, user, request);
    }

    @PostMapping("/resend-mfa")
    public ResponseEntity<?> resendMfa(@RequestBody Map<String, String> payload) {
        String challengeId = trimOrEmpty(payload.get("challengeId"));
        MfaOtpService.OtpChallenge fresh = mfaOtpService.resendChallenge(challengeId);
        return ResponseEntity.ok(Map.of(
                "mfaRequired", true,
                "challengeId", fresh.challengeId(),
                "email", fresh.email(),
                "expiresInSeconds", 300,
                "demoOtp", fresh.otp(),
                "message", "A new 6-digit code has been generated."
        ));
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
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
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
            user.setPhone(trimOrEmpty(payload.get("phone")));
        }
        if (payload.containsKey("shippingAddress")) {
            user.setShippingAddress(trimOrEmpty(payload.get("shippingAddress")));
        }
        User updated = userService.updateProfile(user);
        return ResponseEntity.ok(buildUserDto(updated));
    }

    @PutMapping("/mfa")
    public ResponseEntity<?> toggleMfa(Authentication authentication, @RequestBody Map<String, Object> payload) {
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            return ResponseEntity.status(401).body(Map.of("error", "Not logged in"));
        }
        boolean enabled = Boolean.parseBoolean(String.valueOf(payload.getOrDefault("enabled", true)));
        User user = userService.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        userService.setMfaEnabled(user.getId(), enabled);
        return ResponseEntity.ok(Map.of(
                "mfaEnabled", enabled,
                "message", enabled ? "2-Step Verification (MFA) enabled!" : "2-Step Verification (MFA) disabled."
        ));
    }

    @PutMapping("/change-password")
    public ResponseEntity<?> changePassword(Authentication authentication, @RequestBody Map<String, String> payload) {
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            return ResponseEntity.status(401).body(Map.of("error", "Not logged in"));
        }
        String oldPassword = payload.get("oldPassword") != null ? payload.get("oldPassword") : "";
        String newPassword = payload.get("newPassword") != null ? payload.get("newPassword") : "";
        if (newPassword.length() < 8) {
            throw new IllegalArgumentException("New password must be at least 8 characters long");
        }
        User user = userService.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        userService.changePassword(user.getId(), oldPassword, newPassword);
        return ResponseEntity.ok(Map.of("message", "Password updated successfully!"));
    }

    private ResponseEntity<Map<String, Object>> completeSessionLogin(Authentication auth,
                                                                     User user,
                                                                     HttpServletRequest request) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);

        HttpSession session = request.getSession(true);
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);

        user.setLastLogin(LocalDateTime.now());
        userService.updateProfile(user);

        Map<String, Object> body = buildUserDto(user);
        body.put("mfaRequired", false);
        return ResponseEntity.ok(body);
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
        dto.put("shippingAddress", user.getShippingAddress() != null ? user.getShippingAddress() : "");
        dto.put("mfaEnabled", Boolean.TRUE.equals(user.getMfaEnabled()));
        dto.put("createdAt", user.getCreatedAt());
        return dto;
    }

    private String trimOrEmpty(Object value) {
        return value != null ? value.toString().trim() : "";
    }
}
