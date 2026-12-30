package com.finora.repository;

import com.finora.domain.BankCard;
import com.finora.domain.CardStatus;
import org.springframework.data.repository.Repository;
import java.util.List;
import java.util.Optional;

public interface BankCardRepository extends Repository<BankCard, Long> {
    BankCard save(BankCard card);
    Optional<BankCard> findById(Long id);
    List<BankCard> findAllByOrderById();
    List<BankCard> findByAccountIdOrderById(Long accountId);
    long countByAccountIdAndStatusNot(Long accountId, CardStatus status);
    long count();
}
