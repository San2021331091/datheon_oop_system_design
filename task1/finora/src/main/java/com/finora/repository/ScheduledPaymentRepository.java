package com.finora.repository;

import com.finora.domain.ScheduledPayment;
import com.finora.domain.ScheduledStatus;
import org.springframework.data.repository.Repository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ScheduledPaymentRepository extends Repository<ScheduledPayment, Long> {
    ScheduledPayment save(ScheduledPayment payment);
    Optional<ScheduledPayment> findById(Long id);
    List<ScheduledPayment> findAllByOrderByNextDueDateAscIdAsc();
    List<ScheduledPayment> findByStatusAndNextDueDateLessThanEqualOrderByNextDueDateAscIdAsc(ScheduledStatus status, LocalDate date);
    boolean existsByFromAccountIdAndStatus(Long fromAccountId, ScheduledStatus status);
    long count();
}
