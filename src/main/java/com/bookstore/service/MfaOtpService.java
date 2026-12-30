package com.bookstore.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple Multi-Factor Authentication (MFA) 6-Digit OTP Service.
 * Uses SecureRandom + ConcurrentHashMap (O(1) lookup, 5-minute expiry, max 5 wrong tries).
 */
@Service
public class MfaOtpService {

    private static final Logger log = LoggerFactory.getLogger(MfaOtpService.class);
    private static final long OTP_VALID_MS = 5 * 60 * 1000L; // 5 minutes
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_PENDING_CHALLENGES = 512;

    private final SecureRandom random = new SecureRandom();
    private final Map<String, OtpChallenge> challenges = new ConcurrentHashMap<>();

    public record OtpChallenge(String challengeId, String email, String otp, long expiresAtMs, int attemptsLeft) {}

    public OtpChallenge createChallenge(String email) {
        if (challenges.size() > MAX_PENDING_CHALLENGES) {
            cleanupExpired();
        }
        String challengeId = UUID.randomUUID().toString();
        String otp = String.format("%06d", random.nextInt(1_000_000));
        OtpChallenge challenge = new OtpChallenge(
                challengeId,
                email.trim().toLowerCase(),
                otp,
                System.currentTimeMillis() + OTP_VALID_MS,
                MAX_ATTEMPTS
        );
        challenges.put(challengeId, challenge);
        log.info("[BookStore MFA] Generated 6-digit OTP {} for {}", otp, challenge.email());
        return challenge;
    }

    public OtpChallenge resendChallenge(String oldChallengeId) {
        OtpChallenge existing = challenges.remove(oldChallengeId);
        if (existing == null) {
            throw new IllegalArgumentException("MFA session expired. Please login again.");
        }
        return createChallenge(existing.email());
    }

    /**
     * Verifies OTP and returns the authenticated user's email on success.
     */
    public String verifyOtp(String challengeId, String submittedOtp) {
        if (challengeId == null || challengeId.isBlank() || submittedOtp == null || submittedOtp.isBlank()) {
            throw new IllegalArgumentException("Verification code is required");
        }
        OtpChallenge challenge = challenges.get(challengeId);
        if (challenge == null) {
            throw new IllegalArgumentException("Invalid or expired MFA session. Please login again.");
        }
        if (System.currentTimeMillis() > challenge.expiresAtMs()) {
            challenges.remove(challengeId);
            throw new IllegalArgumentException("OTP expired after 5 minutes. Please login again.");
        }
        if (!challenge.otp().equals(submittedOtp.trim())) {
            int remaining = challenge.attemptsLeft() - 1;
            if (remaining <= 0) {
                challenges.remove(challengeId);
                throw new IllegalArgumentException("Too many incorrect OTP attempts. Please login again.");
            }
            challenges.put(challengeId, new OtpChallenge(
                    challenge.challengeId(), challenge.email(), challenge.otp(), challenge.expiresAtMs(), remaining));
            throw new IllegalArgumentException("Invalid OTP code. " + remaining + " attempt(s) remaining.");
        }
        challenges.remove(challengeId);
        return challenge.email();
    }

    private void cleanupExpired() {
        long now = System.currentTimeMillis();
        challenges.entrySet().removeIf(e -> now > e.getValue().expiresAtMs());
    }
}
