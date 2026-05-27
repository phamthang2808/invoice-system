package com.accounting.exceptions;


import java.util.HashMap;
import java.util.Map;

import com.accounting.utils.MessageKeys;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.accounting.components.LocalizationUtils;

import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;

@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final LocalizationUtils localizationUtils;

    /**
     * Xử lý lỗi đăng nhập: Email hoặc mật khẩu không đúng
     */
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentialsException(BadCredentialsException ex) {
        String message = localizationUtils.getLocalizedMessage(MessageKeys.WRONG_EMAIL_PASSWORD);
        ErrorResponse error = ErrorResponse.builder()
                .message(message)
                .status(HttpStatus.UNAUTHORIZED.value())
                .data(null)
                .build();
        return new ResponseEntity<>(error, HttpStatus.UNAUTHORIZED);
    }

    /**
     * Xử lý AuthenticationException (custom exception)
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationException(
            AuthenticationException ex) {
        String message = ex.getMessage() != null
                ? ex.getMessage()
                : localizationUtils.getLocalizedMessage(MessageKeys.WRONG_EMAIL_PASSWORD);
        ErrorResponse error = ErrorResponse.builder()
                .message(message)
                .status(HttpStatus.UNAUTHORIZED.value())
                .data(null)
                .build();
        return new ResponseEntity<>(error, HttpStatus.UNAUTHORIZED);
    }

    /**
     * Xử lý Spring Security AuthenticationException
     */
    @ExceptionHandler(org.springframework.security.core.AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleSpringAuthenticationException(
            org.springframework.security.core.AuthenticationException ex) {
        String message = localizationUtils.getLocalizedMessage(MessageKeys.WRONG_EMAIL_PASSWORD);
        ErrorResponse error = ErrorResponse.builder()
                .message(message)
                .status(HttpStatus.UNAUTHORIZED.value())
                .data(null)
                .build();
        return new ResponseEntity<>(error, HttpStatus.UNAUTHORIZED);
    }

    /**
     * Xử lý DataNotFoundException
     */
    @ExceptionHandler(DataNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleDataNotFoundException(DataNotFoundException ex) {
        // Nếu exception có message tùy chỉnh, dùng message đó, không localize
        // Nếu không, dùng default message đã được localize
        String message = ex.getMessage() != null
                ? ex.getMessage()
                : localizationUtils.getLocalizedMessage(MessageKeys.DATA_NOT_FOUND);
        ErrorResponse error = ErrorResponse.builder()
                .message(message)
                .status(HttpStatus.NOT_FOUND.value())
                .data(null)
                .build();
        return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
    }

    /**
     * Xử lý InvalidParamException
     */
    @ExceptionHandler(InvalidParamException.class)
    public ResponseEntity<ErrorResponse> handleInvalidParamException(InvalidParamException ex) {
        String message = ex.getMessage() != null
                ? ex.getMessage()
                : localizationUtils.getLocalizedMessage(MessageKeys.INVALID_PARAM);
        ErrorResponse error = ErrorResponse.builder()
                .message(message)
                .status(HttpStatus.BAD_REQUEST.value())
                .data(null)
                .build();
        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }

    /**
     * Xử lý PermissionDenyException
     */
    @ExceptionHandler(PermissionDenyException.class)
    public ResponseEntity<ErrorResponse> handlePermissionDenyException(PermissionDenyException ex) {
        String message = ex.getMessage() != null
                ? ex.getMessage()
                : localizationUtils.getLocalizedMessage(MessageKeys.PERMISSION_DENIED);
        ErrorResponse error = ErrorResponse.builder()
                .message(message)
                .status(HttpStatus.FORBIDDEN.value())
                .data(null)
                .build();
        return new ResponseEntity<>(error, HttpStatus.FORBIDDEN);
    }

    /**
     * Xử lý UnauthorizedException (chưa đăng nhập)
     */
    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ErrorResponse> handleUnauthorizedException(UnauthorizedException ex) {
        String message = ex.getMessage() != null
                ? ex.getMessage()
                : localizationUtils.getLocalizedMessage(MessageKeys.UNAUTHORIZED);
        ErrorResponse error = ErrorResponse.builder()
                .message(message)
                .status(HttpStatus.UNAUTHORIZED.value())
                .data(null)
                .build();
        return new ResponseEntity<>(error, HttpStatus.UNAUTHORIZED);
    }

    /**
     * Xử lý MethodArgumentNotValidException (@Valid on @RequestBody)
     * Trả về chi tiết lỗi validation cho từng field
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentNotValidException(
            MethodArgumentNotValidException ex) {

        // Lấy lỗi đầu tiên
        FieldError firstError = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .orElse(null);

        String message = firstError != null
                ? firstError.getDefaultMessage()
                : "Lỗi xác thực dữ liệu";

        ErrorResponse error = ErrorResponse.builder()
                .message(message)
                .status(HttpStatus.BAD_REQUEST.value())
                .data(null)
                .build();

        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }

    /**
     * Xử lý ConstraintViolationException (@Validated on class level)
     * Trả về chi tiết lỗi constraint violation
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolationException(
            ConstraintViolationException ex) {

        Map<String, String> errors = new HashMap<>();
        ex.getConstraintViolations().forEach(violation ->
                errors.put(violation.getPropertyPath().toString(), violation.getMessage())
        );

        ErrorResponse error = ErrorResponse.builder()
                .message("Lỗi xác thực dữ liệu")
                .status(HttpStatus.BAD_REQUEST.value())
                .data(errors)
                .build();

        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }

    /**
     * Xử lý IllegalArgumentException (validation errors)
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgumentException(IllegalArgumentException ex) {
        String message = ex.getMessage() != null
                ? ex.getMessage()
                : localizationUtils.getLocalizedMessage(MessageKeys.INVALID_PARAM);
        ErrorResponse error = ErrorResponse.builder()
                .message(message)
                .status(HttpStatus.BAD_REQUEST.value())
                .data(null)
                .build();
        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }

    /**
     * Xử lý ConflictException (409 Conflict - dữ liệu đã tồn tại)
     */
    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ErrorResponse> handleConflictException(ConflictException ex) {
        String message = ex.getMessage() != null
                ? ex.getMessage()
                : localizationUtils.getLocalizedMessage(MessageKeys.CONFLICT);
        ErrorResponse error = ErrorResponse.builder()
                .message(message)
                .status(HttpStatus.CONFLICT.value())
                .data(null)
                .build();
        return new ResponseEntity<>(error, HttpStatus.CONFLICT);
    }

    /**
     * Xử lý ValidationException (422 Unprocessable Entity - validation thất bại)
     */
    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(ValidationException ex) {
        String message = ex.getMessage() != null
                ? ex.getMessage()
                : localizationUtils.getLocalizedMessage(MessageKeys.VALIDATION_ERROR);
        ErrorResponse error = ErrorResponse.builder()
                .message(message)
                .status(HttpStatus.UNPROCESSABLE_ENTITY.value())
                .data(null)
                .build();
        return new ResponseEntity<>(error, HttpStatus.UNPROCESSABLE_ENTITY);
    }

    /**
     * Xử lý RuntimeException (Bad Request)
     */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ErrorResponse> handleRuntimeException(RuntimeException ex) {
        String message = ex.getMessage() != null
                ? ex.getMessage()
                : localizationUtils.getLocalizedMessage(MessageKeys.RUNTIME_ERROR);
        ErrorResponse error = ErrorResponse.builder()
                .message(message)
                .status(HttpStatus.BAD_REQUEST.value())
                .data(null)
                .build();
        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }

    /**
     * Xử lý tất cả exceptions khác (Internal Server Error)
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(Exception ex) {
        String message = ex.getMessage() != null
                ? ex.getMessage()
                : localizationUtils.getLocalizedMessage(MessageKeys.INTERNAL_SERVER_ERROR);
        ErrorResponse error = ErrorResponse.builder()
                .message(message)
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .data(null)
                .build();
        return new ResponseEntity<>(error, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}


