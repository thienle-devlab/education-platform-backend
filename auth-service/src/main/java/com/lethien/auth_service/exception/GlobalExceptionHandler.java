package com.lethien.auth_service.exception;

import com.lethien.common_lib.dto.ApiResponse;
import com.lethien.common_lib.dto.ErrorDetails;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.HashMap;
import java.util.Map;

/**
 * Global exception handler for all controllers
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    // ============================================
    // 400 — BAD REQUEST
    // ============================================

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(
            MethodArgumentNotValidException ex, WebRequest request) {

        Map<String, String> fieldErrors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach(error -> {
            String field = error instanceof FieldError fe ? fe.getField() : error.getObjectName();
            fieldErrors.put(field, error.getDefaultMessage());
        });
        log.warn("Validation failed at {} on fields: {}", extractPath(request), fieldErrors.keySet());

        ErrorDetails details = ErrorDetails.builder()
                .code("VALIDATION_ERROR")
                .message("Validation failed")
                .fieldErrors(fieldErrors)
                .path(extractPath(request))
                .build();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(400, "Validation failed", details));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotReadable(
            HttpMessageNotReadableException ex, WebRequest request) {
        log.warn("Unreadable request body at {}", extractPath(request));
        return build(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST",
                "Request body is malformed or contains an invalid value", request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex, WebRequest request) {
        String message = "Invalid value for parameter '" + ex.getName() + "'";
        log.warn("Type mismatch at {}: {}", extractPath(request), message);
        return build(HttpStatus.BAD_REQUEST, "INVALID_PARAMETER", message, request);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingParameter(
            MissingServletRequestParameterException ex, WebRequest request) {
        String message = "Required parameter '" + ex.getParameterName() + "' is missing";
        log.warn("Missing parameter at {}: {}", extractPath(request), message);
        return build(HttpStatus.BAD_REQUEST, "MISSING_PARAMETER", message, request);
    }

    @ExceptionHandler(PasswordMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handlePasswordMismatch(
            PasswordMismatchException ex, WebRequest request) {
        log.warn("Password mismatch at {}", extractPath(request));
        return build(HttpStatus.BAD_REQUEST, "PASSWORD_MISMATCH", ex.getMessage(), request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> handleIllegalArgument(
            IllegalArgumentException ex, WebRequest request) {
        log.warn("Illegal argument at {}: {}", extractPath(request), ex.getMessage());
        return build(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", ex.getMessage(), request);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiResponse<Void>> handleIllegalState(
            IllegalStateException ex, WebRequest request) {
        log.warn("Illegal state at {}: {}", extractPath(request), ex.getMessage());
        return build(HttpStatus.BAD_REQUEST, "INVALID_STATE", ex.getMessage(), request);
    }

    // ============================================
    // 401 — UNAUTHORIZED
    // ============================================

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidCredentials(
            InvalidCredentialsException ex, WebRequest request) {
        log.warn("Invalid credentials at {}", extractPath(request));
        return build(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", ex.getMessage(), request);
    }

    @ExceptionHandler(InvalidTokenException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidToken(
            InvalidTokenException ex, WebRequest request) {
        log.warn("Invalid token at {}: {}", extractPath(request), ex.getMessage());
        return build(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", ex.getMessage(), request);
    }

    // ============================================
    // 403 — FORBIDDEN
    // ============================================

    @ExceptionHandler(AccountLockedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccountLocked(
            AccountLockedException ex, WebRequest request) {
        log.warn("Account locked at {}", extractPath(request));
        return build(HttpStatus.FORBIDDEN, "ACCOUNT_LOCKED", ex.getMessage(), request);
    }

    @ExceptionHandler(AccountNotVerifiedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccountNotVerified(
            AccountNotVerifiedException ex, WebRequest request) {
        log.warn("Account not verified at {}", extractPath(request));
        return build(HttpStatus.FORBIDDEN, "ACCOUNT_NOT_VERIFIED", ex.getMessage(), request);
    }

    @ExceptionHandler(AccountSuspendedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccountSuspended(
            AccountSuspendedException ex, WebRequest request) {
        log.warn("Account suspended at {}", extractPath(request));
        return build(HttpStatus.FORBIDDEN, "ACCOUNT_SUSPENDED", ex.getMessage(), request);
    }

    @ExceptionHandler(AccountNotActiveException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccountNotActive(
            AccountNotActiveException ex, WebRequest request) {
        log.warn("Account not active at {}", extractPath(request));
        return build(HttpStatus.FORBIDDEN, "ACCOUNT_NOT_ACTIVE", ex.getMessage(), request);
    }

    @ExceptionHandler(OriginNotAllowedException.class)
    public ResponseEntity<ApiResponse<Void>> handleOriginNotAllowed(
            OriginNotAllowedException ex, WebRequest request) {
        log.warn("Origin not allowed at {}", extractPath(request));
        return build(HttpStatus.FORBIDDEN, "ORIGIN_NOT_ALLOWED", "Origin is not allowed", request);
    }

    // ============================================
    // 404 / 405 / 409
    // ============================================

    @ExceptionHandler(AccountNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccountNotFound(
            AccountNotFoundException ex, WebRequest request) {
        log.warn("Account not found at {}", extractPath(request));
        return build(HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND", ex.getMessage(), request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNoResource(
            NoResourceFoundException ex, WebRequest request) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", "Endpoint not found", request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, WebRequest request) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED",
                "HTTP method '" + ex.getMethod() + "' is not supported for this endpoint", request);
    }

    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ResponseEntity<ApiResponse<Void>> handleEmailAlreadyExists(
            EmailAlreadyExistsException ex, WebRequest request) {
        log.warn("Email already exists at {}", extractPath(request));
        return build(HttpStatus.CONFLICT, "EMAIL_EXISTS", ex.getMessage(), request);
    }

    // ============================================
    // 500 — INTERNAL SERVER ERROR
    // ============================================

    /**
     * Catch-all. Ghi đầy đủ stack trace vào log nhưng KHÔNG trả thông tin nội bộ cho client
     * (bản cũ ghi ex.getMessage() vào error.path nên lộ thông điệp lỗi).
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGlobalException(
            Exception ex, WebRequest request) {
        log.error("Unexpected error at {}: ", extractPath(request), ex);

        ErrorDetails details = ErrorDetails.of(
                "INTERNAL_ERROR", "An unexpected error occurred. Please try again later.");
        details.setPath(extractPath(request));

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(500, "Internal server error", details));
    }

    // ============================================
    // HELPERS
    // ============================================

    private ResponseEntity<ApiResponse<Void>> build(
            HttpStatus status, String code, String message, WebRequest request) {
        ErrorDetails details = ErrorDetails.of(code, message);
        details.setPath(extractPath(request));
        return ResponseEntity.status(status)
                .body(ApiResponse.error(status.value(), message, details));
    }

    private String extractPath(WebRequest request) {
        return request.getDescription(false).replace("uri=", "");
    }

}
