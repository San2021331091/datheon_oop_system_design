package com.portfolio.notify.presentation.controller;

import com.portfolio.notify.application.registry.UnsupportedChannelException;
import com.portfolio.notify.application.service.ChannelDisabledException;
import com.portfolio.notify.application.service.InvalidNotificationException;
import com.portfolio.notify.presentation.dto.ApiError;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> validation(MethodArgumentNotValidException exception) {
        List<String> details = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage()).toList();
        return error(HttpStatus.BAD_REQUEST, "Please check the submitted fields.", details);
    }

    @ExceptionHandler({InvalidNotificationException.class, ConstraintViolationException.class,
            HttpMessageNotReadableException.class, UnsupportedChannelException.class})
    ResponseEntity<ApiError> badRequest(RuntimeException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getMessage() == null ? "Request could not be read." : exception.getMessage(), List.of());
    }

    @ExceptionHandler(ChannelDisabledException.class)
    ResponseEntity<ApiError> disabled(ChannelDisabledException exception) {
        return error(HttpStatus.CONFLICT, exception.getMessage(), List.of());
    }

    @ExceptionHandler(NotificationNotFoundException.class)
    ResponseEntity<ApiError> notFound(NotificationNotFoundException exception) {
        return error(HttpStatus.NOT_FOUND, exception.getMessage(), List.of());
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String message, List<String> details) {
        return ResponseEntity.status(status).body(new ApiError(message, status.value(), Instant.now(), details));
    }
}
