package com.parking.api.exception;


import com.parking.domain.exception.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.time.LocalDateTime;
import java.util.Map;
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler({VehicleAlreadyParkedException.class, NoAvailableSlotException.class,
        ParkingLotFullException.class, TicketAlreadyCompletedException.class, InvalidParkingSlotException.class})
    ResponseEntity<?> conflict(RuntimeException e, HttpServletRequest req) { return body(HttpStatus.CONFLICT, e, req); }

    @ExceptionHandler({TicketNotFoundException.class, VehicleNotFoundException.class, PricingRuleNotFoundException.class})
    ResponseEntity<?> notFound(RuntimeException e, HttpServletRequest req) { return body(HttpStatus.NOT_FOUND, e, req); }

    @ExceptionHandler({InvalidVehicleException.class, IllegalArgumentException.class, PaymentFailedException.class})
    ResponseEntity<?> badRequest(RuntimeException e, HttpServletRequest req) { return body(HttpStatus.BAD_REQUEST, e, req); }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<?> validation(MethodArgumentNotValidException e, HttpServletRequest req) {
        String msg = e.getBindingResult().getFieldErrors().stream()
            .map(f -> f.getField() + ": " + f.getDefaultMessage()).findFirst().orElse("Validation failed.");
        return body(HttpStatus.BAD_REQUEST, new IllegalArgumentException(msg), req);
    }
    @ExceptionHandler(Exception.class)
    ResponseEntity<?> unexpected(Exception e, HttpServletRequest req) {
        return body(HttpStatus.INTERNAL_SERVER_ERROR,
            new IllegalStateException("Something went wrong. Please try again."), req);
    }
    private ResponseEntity<?> body(HttpStatus status, RuntimeException e, HttpServletRequest req) {
        return ResponseEntity.status(status).body(Map.of(
            "timestamp", LocalDateTime.now().toString(),
            "status", status.value(),
            "error", status.name(),
            "message", e.getMessage() == null ? status.getReasonPhrase() : e.getMessage(),
            "path", req.getRequestURI()));
    }
}
