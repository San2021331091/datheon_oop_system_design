package com.parking.domain.model;


import com.parking.domain.enums.PaymentMethod;
import com.parking.domain.enums.PaymentStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
public class Payment {
    private final UUID id; private final UUID ticketId; private final BigDecimal amount;
    private final PaymentMethod paymentMethod; private PaymentStatus paymentStatus;
    private final LocalDateTime paymentTime; private final String idempotencyKey;
    public Payment(UUID id, UUID ticketId, BigDecimal amount, PaymentMethod method, PaymentStatus status,
                   LocalDateTime time, String idempotencyKey) {
        this.id = id == null ? UUID.randomUUID() : id; this.ticketId = ticketId; this.amount = amount;
        this.paymentMethod = method; this.paymentStatus = status; this.paymentTime = time; this.idempotencyKey = idempotencyKey;
    }
    public void markSuccess() { paymentStatus = PaymentStatus.SUCCESS; }
    public void markFailed() { paymentStatus = PaymentStatus.FAILED; }
    public UUID getId(){return id;} public UUID getTicketId(){return ticketId;} public BigDecimal getAmount(){return amount;}
    public PaymentMethod getPaymentMethod(){return paymentMethod;} public PaymentStatus getPaymentStatus(){return paymentStatus;}
    public LocalDateTime getPaymentTime(){return paymentTime;} public String getIdempotencyKey(){return idempotencyKey;}
}
