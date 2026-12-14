
package com.nexora.banking.statement.service;

import com.nexora.banking.statement.dto.response.StatementResponse;
import com.nexora.banking.statement.validator.StatementDateValidator;
import com.nexora.banking.statement.validator.StatementIntegrityValidator;
import com.nexora.banking.statement.validator.StatementLedgerContinuityValidator;
import com.nexora.banking.statement.validator.StatementOpeningBalanceValidator;
import com.nexora.banking.statement.validator.TransactionBalanceValidator;
import com.nexora.banking.transaction.entity.Transaction;
import com.nexora.banking.transaction.enums.TransactionType;
import com.nexora.banking.transaction.repository.TransactionRepository;
import com.nexora.banking.user.entity.User;
import com.nexora.banking.wallet.entity.Wallet;
import com.nexora.banking.wallet.enums.Currency;
import com.nexora.banking.wallet.enums.WalletStatus;
import com.nexora.banking.wallet.exceptions.WalletNotFoundException;
import com.nexora.banking.wallet.repository.WalletRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StatementServiceImplTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private TransactionRepository transactionRepository;

    private StatementServiceImpl statementService;

    private User user;
    private Wallet wallet;

    private UUID userId;
    private UUID walletId;

    @BeforeEach
    void setUp() {

        userId = UUID.randomUUID();
        walletId = UUID.randomUUID();

        user = new User();
        user.setId(userId);
        user.setEmail("customer@example.com");

        wallet = Wallet.builder()
                .user(user)
                .balance(new BigDecimal("60000.00"))
                .accountNumber("1234567890")
                .currency(Currency.NGN)
                .status(WalletStatus.ACTIVE)
                .build();

        wallet.setId(walletId);

        statementService = new StatementServiceImpl(
                walletRepository,
                transactionRepository,
                new StatementDateValidator(),
                new StatementIntegrityValidator(),
                new StatementLedgerContinuityValidator(),
                new TransactionBalanceValidator(),
                new StatementOpeningBalanceValidator()
        );
    }

    @Test
    void shouldUseZeroBalanceForHistoricalPeriodWithoutTransactions() {

        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 1, 31);

        when(walletRepository.findByUserId(userId))
                .thenReturn(Optional.of(wallet));

        when(transactionRepository.findForStatement(
                eq(walletId),
                any(Instant.class),
                any(Instant.class)
        )).thenReturn(List.of());

        when(transactionRepository
                .findFirstByWalletIdAndCreatedAtLessThanOrderByCreatedAtDescIdDesc(
                        eq(walletId),
                        any(Instant.class)
                )).thenReturn(Optional.empty());

        StatementResponse response =
                statementService.generateStatement(user, from, to);

        assertEquals(
                0,
                response.openingBalance().compareTo(BigDecimal.ZERO)
        );

        assertEquals(
                0,
                response.closingBalance().compareTo(BigDecimal.ZERO)
        );

        assertTrue(response.transactions().isEmpty());

        verify(transactionRepository).findForStatement(
                eq(walletId),
                any(Instant.class),
                any(Instant.class)
        );
    }

    @Test
    void shouldUsePreviousTransactionBalanceAsOpeningBalance() {

        LocalDate from = LocalDate.of(2026, 2, 1);
        LocalDate to = LocalDate.of(2026, 2, 28);

        Transaction previousTransaction = Transaction.builder()
                .balanceBefore(new BigDecimal("10000.00"))
                .balanceAfter(new BigDecimal("15000.00"))
                .build();

        when(walletRepository.findByUserId(userId))
                .thenReturn(Optional.of(wallet));

        when(transactionRepository.findForStatement(
                eq(walletId),
                any(Instant.class),
                any(Instant.class)
        )).thenReturn(List.of());

        when(transactionRepository
                .findFirstByWalletIdAndCreatedAtLessThanOrderByCreatedAtDescIdDesc(
                        eq(walletId),
                        any(Instant.class)
                )).thenReturn(Optional.of(previousTransaction));

        StatementResponse response =
                statementService.generateStatement(user, from, to);

        assertEquals(
                0,
                response.openingBalance().compareTo(
                        new BigDecimal("15000.00")
                )
        );

        assertEquals(
                0,
                response.closingBalance().compareTo(
                        new BigDecimal("15000.00")
                )
        );
    }

    @Test
    void shouldCalculateStatementBalancesFromPeriodTransactions() {

        LocalDate from = LocalDate.of(2026, 3, 1);
        LocalDate to = LocalDate.of(2026, 3, 31);

        Transaction credit = Transaction.builder()
                .type(TransactionType.CREDIT)
                .amount(new BigDecimal("5000.00"))
                .balanceBefore(new BigDecimal("15000.00"))
                .balanceAfter(new BigDecimal("20000.00"))
                .reference("TXN-CREDIT")
                .description("Deposit")
                .build();

        credit.setCreatedAt(Instant.parse("2026-03-10T10:00:00Z"));

        Transaction debit = Transaction.builder()
                .type(TransactionType.DEBIT)
                .amount(new BigDecimal("2000.00"))
                .balanceBefore(new BigDecimal("20000.00"))
                .balanceAfter(new BigDecimal("18000.00"))
                .reference("TXN-DEBIT")
                .description("Withdrawal")
                .build();

        debit.setCreatedAt(Instant.parse("2026-03-15T10:00:00Z"));

        when(walletRepository.findByUserId(userId))
                .thenReturn(Optional.of(wallet));

        when(transactionRepository.findForStatement(
                eq(walletId),
                any(Instant.class),
                any(Instant.class)
        )).thenReturn(List.of(credit, debit));

        when(transactionRepository
                .findFirstByWalletIdAndCreatedAtLessThanOrderByCreatedAtDescIdDesc(
                        eq(walletId),
                        any(Instant.class)
                )).thenReturn(Optional.empty());

        StatementResponse response =
                statementService.generateStatement(user, from, to);

        assertEquals(
                0,
                response.openingBalance().compareTo(
                        new BigDecimal("15000.00")
                )
        );

        assertEquals(
                0,
                response.closingBalance().compareTo(
                        new BigDecimal("18000.00")
                )
        );

        assertEquals(
                0,
                response.totalCredits().compareTo(
                        new BigDecimal("5000.00")
                )
        );

        assertEquals(
                0,
                response.totalDebits().compareTo(
                        new BigDecimal("2000.00")
                )
        );

        assertEquals(2, response.transactions().size());
    }

    @Test
    void shouldThrowWhenWalletDoesNotExist() {

        when(walletRepository.findByUserId(userId))
                .thenReturn(Optional.empty());

        assertThrows(
                WalletNotFoundException.class,
                () -> statementService.generateStatement(
                        user,
                        LocalDate.of(2026, 1, 1),
                        LocalDate.of(2026, 1, 31)
                )
        );

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldRejectInvalidDateRange() {

        assertThrows(
                RuntimeException.class,
                () -> statementService.generateStatement(
                        user,
                        LocalDate.of(2026, 2, 1),
                        LocalDate.of(2026, 1, 1)
                )
        );

        verifyNoInteractions(walletRepository);
        verifyNoInteractions(transactionRepository);
    }
}
