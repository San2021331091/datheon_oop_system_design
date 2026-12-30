package com.finora.service;

import com.finora.domain.*;
import com.finora.exception.BankingException;
import com.finora.repository.LedgerRepository;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TransactionServiceTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-04-18T12:00:00Z"), ZoneOffset.UTC);
    private final AccountService accounts = mock(AccountService.class);
    private final LedgerRepository ledger = mock(LedgerRepository.class);
    private final TransactionService service = new TransactionService(accounts, ledger, clock, mock(NotificationService.class));

    @Test void rejectedWithdrawalsAndStaleVersionsSkipTheLedger() {
        var account = new CheckingAccount("A", "Demo", LocalDateTime.now(clock), Money.ZERO, Money.ZERO);
        when(accounts.get(7)).thenReturn(account);
        assertThrows(BankingException.class,
                () -> service.submit(7, 0, TransactionType.WITHDRAWAL, BigDecimal.ONE, ""));
        assertThrows(BankingException.class,
                () -> service.submit(7, 3, TransactionType.DEPOSIT, BigDecimal.ONE, ""));
        verifyNoInteractions(ledger);
    }
}
