package com.finora.repository;

import com.finora.domain.Loan;
import com.finora.domain.LoanStatus;
import org.springframework.data.repository.Repository;
import java.util.List;
import java.util.Optional;

public interface LoanRepository extends Repository<Loan, Long> {
    Loan save(Loan loan);
    Optional<Loan> findById(Long id);
    List<Loan> findAllByOrderByIdDesc();
    boolean existsByAccountIdAndStatus(Long accountId, LoanStatus status);
    long count();
}
