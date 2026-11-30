package com.omseek.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RestControllerAdvice
public class globalexceptionhandler {

    private String requestId(HttpServletRequest request) {
        var id = request.getHeader("X-Request-Id");
        return id != null ? id : UUID.randomUUID().toString();
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<apiresponse<Void>> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        var errors = new HashMap<String, Object>();
        for (var error : ex.getBindingResult().getAllErrors()) {
            if (error instanceof FieldError fe) {
                errors.put(fe.getField(), fe.getDefaultMessage());
            } else {
                errors.put(error.getObjectName(), error.getDefaultMessage());
            }
        }
        return ResponseEntity.badRequest().body(apiresponse.error("Validation failed", errors, requestId(request)));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<apiresponse<Void>> handleConstraintViolation(ConstraintViolationException ex, HttpServletRequest request) {
        var errors = new HashMap<String, Object>();
        ex.getConstraintViolations().forEach(v -> errors.put(v.getPropertyPath().toString(), v.getMessage()));
        return ResponseEntity.badRequest().body(apiresponse.error("Validation failed", errors, requestId(request)));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<apiresponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        Map<String, Object> errors = new HashMap<>();
        errors.put(ex.getName(), "Invalid value for parameter: " + ex.getValue());
        return ResponseEntity.badRequest().body(apiresponse.error("Invalid parameter", errors, requestId(request)));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<apiresponse<Void>> handleMissingParam(MissingServletRequestParameterException ex, HttpServletRequest request) {
        Map<String, Object> errors = new HashMap<>();
        errors.put(ex.getParameterName(), "Required parameter is missing");
        return ResponseEntity.badRequest().body(apiresponse.error("Missing parameter", errors, requestId(request)));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<apiresponse<Void>> handleNotReadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
        return ResponseEntity.badRequest().body(apiresponse.error("Invalid request body", requestId(request)));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<apiresponse<Void>> handleMaxSize(MaxUploadSizeExceededException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(apiresponse.error("File too large", requestId(request)));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<apiresponse<Void>> handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        var msg = ex.getMostSpecificCause().getMessage();
        if (msg != null && msg.contains("duplicate key")) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(apiresponse.error("A record with this value already exists", requestId(request)));
        }
        return ResponseEntity.status(HttpStatus.CONFLICT).body(apiresponse.error("Data conflict", requestId(request)));
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<apiresponse<Void>> handleBadCredentials(BadCredentialsException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(apiresponse.error("Email or password is wrong", requestId(request)));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<apiresponse<Void>> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(apiresponse.error("You do not have permission to perform this action", requestId(request)));
    }

    @ExceptionHandler(ratelimitservice.RateLimitExceededException.class)
    public ResponseEntity<apiresponse<Void>> handleRateLimit(
            ratelimitservice.RateLimitExceededException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .body(apiresponse.error(ex.getMessage(), requestId(request)));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<apiresponse<Void>> handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest request) {
        return ResponseEntity.badRequest().body(apiresponse.error(ex.getMessage(), requestId(request)));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<apiresponse<Void>> handleIllegalState(IllegalStateException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(apiresponse.error(ex.getMessage(), requestId(request)));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<apiresponse<Void>> handleGeneric(Exception ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(apiresponse.error("An unexpected error occurred", requestId(request)));
    }
}