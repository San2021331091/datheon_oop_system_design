package com.parking.application.service;


import com.parking.application.port.ParkingPorts.PaymentPort;
import com.parking.domain.enums.PaymentMethod;
import com.parking.domain.enums.PaymentStatus;
import com.parking.domain.exception.PaymentFailedException;
import com.parking.domain.model.Payment;
import com.parking.domain.model.ParkingTicket;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;
@Service
public class PaymentService {
    private final PaymentPort payments; private final Clock clock;
    public PaymentService(PaymentPort payments, Clock clock) { this.payments = payments; this.clock = clock; }
    /** Simulated payment: succeeds for a positive amount and a chosen method. */
    public Payment process(ParkingTicket ticket, BigDecimal amount, PaymentMethod method, String idempotencyKey) {
        if (method == null) throw new PaymentFailedException("Choose a payment method.");
        if (amount == null || amount.signum() < 0) throw new PaymentFailedException("Payment amount is invalid.");
        Payment payment = new Payment(UUID.randomUUID(), ticket.getId(), amount, method,
            PaymentStatus.SUCCESS, LocalDateTime.now(clock), idempotencyKey);
        return payments.save(payment);
    }
}
