package com.omseek.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.Map;

public record apiresponse<T>(
    boolean success,
    T data,
    String message,
    @JsonInclude(JsonInclude.Include.NON_NULL) Map<String, Object> errors,
    String requestId,
    Instant timestamp
) {
    public static <T> apiresponse<T> ok(T data) {
        return new apiresponse<>(true, data, null, null, null, Instant.now());
    }

    public static <T> apiresponse<T> ok(T data, String message) {
        return new apiresponse<>(true, data, message, null, null, Instant.now());
    }

    public static <T> apiresponse<T> error(String message) {
        return new apiresponse<>(false, null, message, null, null, Instant.now());
    }

    public static <T> apiresponse<T> error(String message, Map<String, Object> errors) {
        return new apiresponse<>(false, null, message, errors, null, Instant.now());
    }

    public static <T> apiresponse<T> error(String message, String requestId) {
        return new apiresponse<>(false, null, message, null, requestId, Instant.now());
    }

    public static <T> apiresponse<T> error(String message, Map<String, Object> errors, String requestId) {
        return new apiresponse<>(false, null, message, errors, requestId, Instant.now());
    }
}