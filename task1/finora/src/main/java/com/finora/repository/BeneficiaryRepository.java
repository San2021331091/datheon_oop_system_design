package com.finora.repository;

import com.finora.domain.Beneficiary;
import org.springframework.data.repository.Repository;
import java.util.List;
import java.util.Optional;

public interface BeneficiaryRepository extends Repository<Beneficiary, Long> {
    Beneficiary save(Beneficiary beneficiary);
    Optional<Beneficiary> findById(Long id);
    List<Beneficiary> findAllByOrderByName();
    long count();
}
