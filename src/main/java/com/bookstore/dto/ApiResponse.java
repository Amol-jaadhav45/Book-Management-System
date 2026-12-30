package com.bookstore.dto;

import java.time.Instant;

/**
 * Standardized JSON API response envelope for clean REST API contracts.
 */
public class ApiResponse<T> {

    private final boolean success;
    private final String message;
    private final String protocol;
    private final T data;
    private final String timestamp;

    public ApiResponse(boolean success, String message, String protocol, T data) {
        this.success = success;
        this.message = message;
        this.protocol = protocol;
        this.data = data;
        this.timestamp = Instant.now().toString();
    }

    public static <T> ApiResponse<T> ok(String message, String protocol, T data) {
        return new ApiResponse<>(true, message, protocol, data);
    }

    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    public String getProtocol() { return protocol; }
    public T getData() { return data; }
    public String getTimestamp() { return timestamp; }
}
