package com.finora.repository;

import com.finora.domain.SavingsGoal;
import org.springframework.data.repository.Repository;
import java.util.List;
import java.util.Optional;

public interface SavingsGoalRepository extends Repository<SavingsGoal, Long> {
    SavingsGoal save(SavingsGoal goal);
    Optional<SavingsGoal> findById(Long id);
    List<SavingsGoal> findAllByOrderById();
    long count();
}
