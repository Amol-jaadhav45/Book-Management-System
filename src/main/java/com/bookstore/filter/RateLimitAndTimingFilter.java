package com.bookstore.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Security & Performance Filter (beginner-friendly sliding window implementation):
 * 1. Protects login/register and AI chat routes against brute-force or spam using a bounded O(1) Queue per IP.
 * 2. Measures exact server response time and attaches the X-Response-Time-Ms header.
 */
@Component
public class RateLimitAndTimingFilter extends OncePerRequestFilter {

    public static final String REQ_START_NS_ATTR = "bookstore.reqStartNs";
    private static final long WINDOW_MS = 60_000L; // 1 minute
    private static final int MAX_AUTH_REQUESTS = 20;
    private static final int MAX_AI_REQUESTS = 30;
    private static final int MAX_TRACKED_IPS = 256;

    private final Map<String, Deque<Long>> requestWindows = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        long startNs = System.nanoTime();
        request.setAttribute(REQ_START_NS_ATTR, startNs);
        String path = request.getRequestURI();

        Integer limit = resolveLimit(path);
        if (limit != null && isRateLimited(clientKey(request, path), limit)) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Too many requests. Please wait a minute and try again.\",\"status\":429}");
            return;
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            long elapsedMs = Math.max(0L, (System.nanoTime() - startNs) / 1_000_000L);
            if (!response.isCommitted() && !response.containsHeader("X-Response-Time-Ms")) {
                response.setHeader("X-Response-Time-Ms", String.valueOf(elapsedMs));
            }
        }
    }

    private Integer resolveLimit(String path) {
        if ("/api/auth/login-json".equals(path)
                || "/api/auth/login".equals(path)
                || "/api/auth/register".equals(path)
                || "/api/auth/verify-mfa".equals(path)
                || "/api/auth/resend-mfa".equals(path)) {
            return MAX_AUTH_REQUESTS;
        }
        if (path != null && path.startsWith("/api/ai/")) {
            return MAX_AI_REQUESTS;
        }
        return null;
    }

    private String clientKey(HttpServletRequest request, String path) {
        String ip = request.getRemoteAddr();
        return (ip != null ? ip : "unknown") + ":" + (path.startsWith("/api/ai/") ? "ai" : "auth");
    }

    private boolean isRateLimited(String key, int limit) {
        if (requestWindows.size() > MAX_TRACKED_IPS) {
            requestWindows.clear();
        }
        long now = System.currentTimeMillis();
        Deque<Long> timestamps = requestWindows.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > WINDOW_MS) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= limit) {
                return true;
            }
            timestamps.addLast(now);
            return false;
        }
    }
}
