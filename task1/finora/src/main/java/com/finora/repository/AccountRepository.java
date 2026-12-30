package com.finora.repository;

import com.finora.domain.Account;
import org.springframework.data.repository.Repository;
import java.util.List;
import java.util.Optional;

public interface AccountRepository extends Repository<Account, Long> {
    Account save(Account account);
    Optional<Account> findById(Long id);
    List<Account> findAllByOrderById();
    long count();
}
