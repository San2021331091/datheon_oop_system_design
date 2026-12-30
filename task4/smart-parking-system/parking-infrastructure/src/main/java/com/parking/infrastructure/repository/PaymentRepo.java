package com.parking.infrastructure.repository;

import com.parking.domain.enums.PaymentStatus;
import com.parking.infrastructure.entity.Entities.PaymentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepo extends JpaRepository<PaymentEntity, UUID> {
    Optional<PaymentEntity> findByIdempotencyKey(String key);

    Optional<PaymentEntity> findFirstByTicketIdAndPaymentStatus(UUID ticketId, PaymentStatus status);

    @Query("select coalesce(sum(p.amount),0) from PaymentEntity p where p.paymentStatus = :status and p.paymentTime >= :from and p.paymentTime < :to")
    BigDecimal revenue(@Param("status") PaymentStatus status, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    List<PaymentEntity> findByPaymentStatusAndPaymentTimeBetween(PaymentStatus status, LocalDateTime from, LocalDateTime to);
}
