package com.finora.repository;

import com.finora.domain.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface LedgerRepository extends Repository<LedgerTransaction, Long> {
    LedgerTransaction save(LedgerTransaction entry);
    Optional<LedgerTransaction> findById(Long id);
    List<LedgerTransaction> findByReferenceIdOrderByIdAsc(String referenceId);
    boolean existsByReversalOfId(Long reversalOfId);
    long count();

    @Query("""
        select t from LedgerTransaction t
        where (:accountId is null or t.accountId = :accountId)
          and (:type is null or t.type = :type)
          and t.postedAt >= :start and t.postedAt < :end
        order by t.postedAt desc, t.id desc
        """)
    Page<LedgerTransaction> history(Long accountId, TransactionType type,
                                    LocalDateTime start, LocalDateTime end, Pageable page);

    interface Total {
        TransactionType getType();
        BigDecimal getAmount();
    }

    @Query("select t.type as type, sum(t.amount) as amount from LedgerTransaction t group by t.type")
    List<Total> totals();

    interface MonthlyFlow extends Total {
        Integer getYr();
        Integer getMo();
    }

    @Query("""
        select year(t.postedAt) as yr, month(t.postedAt) as mo, t.type as type, sum(t.amount) as amount
        from LedgerTransaction t where t.postedAt >= :start
        group by year(t.postedAt), month(t.postedAt), t.type
        """)
    List<MonthlyFlow> monthlyFlows(LocalDateTime start);

    interface CategoryTotal {
        String getCategory();
        BigDecimal getAmount();
    }

    @Query("""
        select t.category as category, sum(t.amount) as amount from LedgerTransaction t
        where t.category is not null and t.type in :types
        group by t.category order by sum(t.amount) desc
        """)
    List<CategoryTotal> categoryTotals(List<TransactionType> types);
}
