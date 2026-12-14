
package com.nexora.banking.statement.service;

import com.nexora.banking.wallet.exceptions.WalletNotFoundException;
import com.nexora.banking.statement.dto.response.StatementItemResponse;
import com.nexora.banking.statement.dto.response.StatementResponse;
import com.nexora.banking.statement.validator.StatementDateValidator;
import com.nexora.banking.statement.validator.StatementIntegrityValidator;
import com.nexora.banking.statement.validator.StatementLedgerContinuityValidator;
import com.nexora.banking.statement.validator.TransactionBalanceValidator;
import com.nexora.banking.statement.validator.StatementOpeningBalanceValidator;

import com.nexora.banking.transaction.entity.Transaction;
import com.nexora.banking.transaction.enums.TransactionType;
import com.nexora.banking.transaction.repository.TransactionRepository;
import com.nexora.banking.user.entity.User;
import com.nexora.banking.wallet.entity.Wallet;
import com.nexora.banking.wallet.repository.WalletRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StatementServiceImpl implements StatementService {

    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final StatementDateValidator statementDateValidator;
    private final StatementIntegrityValidator statementIntegrityValidator;
    private final StatementLedgerContinuityValidator statementLedgerContinuityValidator;
    private final TransactionBalanceValidator transactionBalanceValidator;
    private final StatementOpeningBalanceValidator statementOpeningBalanceValidator;

    @Override
    @Transactional(readOnly = true)
    public StatementResponse generateStatement(
            User user,
            LocalDate from,
            LocalDate to
    ) {

        statementDateValidator.validate(from, to);

        Wallet wallet = walletRepository
                .findByUserId(user.getId())
                .orElseThrow(
                        () -> new WalletNotFoundException(
                                "Wallet not found."
                        )
                );

        /*
         * Convert requested calendar dates into UTC boundaries.
         *
         * The interval is half-open:
         * [startDate, endDate)
         *
         * This includes every transaction on the final day
         * without including midnight of the following day.
         */
        Instant startDate = from
                .atStartOfDay()
                .toInstant(ZoneOffset.UTC);

        Instant endDate = to
                .plusDays(1)
                .atStartOfDay()
                .toInstant(ZoneOffset.UTC);

        /*
         * Fetch transactions within the requested period.
         */
        List<Transaction> transactions =
                transactionRepository.findForStatement(
                        wallet.getId(),
                        startDate,
                        endDate
                );

        transactions.forEach(transactionBalanceValidator::validate);

        /*
         * Find the most recent transaction before the period.
         *
         * Its balanceAfter represents the opening balance.
         */
        Transaction previousTransaction =
                transactionRepository
                        .findFirstByWalletIdAndCreatedAtLessThanOrderByCreatedAtDescIdDesc(
                                wallet.getId(),
                                startDate
                        )
                        .orElse(null);

        BigDecimal openingBalance;

        if (previousTransaction != null) {

            openingBalance = previousTransaction.getBalanceAfter();

        } else if (!transactions.isEmpty()) {

            /*
             * No earlier transaction exists.
             * Use the first transaction's balanceBefore.
             */
            openingBalance =
                    transactions.get(0).getBalanceBefore();

        } else {

            /*
             * No transactions exist before or during this period.
             *
             * Nexora wallets start at zero, and wallet balance
             * changes are recorded in the transaction ledger.
             *
             * Therefore, the historical balance is zero.
             *
             * Never use wallet.getBalance() here because that
             * represents the current balance, not the historical one.
             */
            openingBalance = BigDecimal.ZERO;
        }

        statementOpeningBalanceValidator.validate(
                openingBalance,
                transactions.isEmpty()
                        ? null
                        : transactions.get(0)
        );

        /*
         * Calculate the closing balance.
         *
         * If transactions occurred, use the final transaction's
         * balanceAfter. Otherwise, the balance remains unchanged.
         */
        BigDecimal closingBalance;

        if (!transactions.isEmpty()) {

            closingBalance =
                    transactions
                            .get(transactions.size() - 1)
                            .getBalanceAfter();

        } else {

            closingBalance = openingBalance;
        }

        /*
         * Calculate total credits and debits.
         */
        BigDecimal totalCredits = BigDecimal.ZERO;
        BigDecimal totalDebits = BigDecimal.ZERO;

        for (Transaction transaction : transactions) {

            if (transaction.getType() == TransactionType.CREDIT) {

                totalCredits = totalCredits.add(
                        transaction.getAmount()
                );

            } else if (
                    transaction.getType() == TransactionType.DEBIT
            ) {

                totalDebits = totalDebits.add(
                        transaction.getAmount()
                );
            }
        }

        /*
         * Verify that consecutive transactions form a
         * continuous ledger balance history.
         */
        statementLedgerContinuityValidator.validate(transactions);

        /*
         * Verify:
         *
         * opening balance + credits - debits = closing balance
         */
        statementIntegrityValidator.validate(
                openingBalance,
                totalCredits,
                totalDebits,
                closingBalance
        );

        /*
         * Convert ledger transactions into statement rows.
         */
        List<StatementItemResponse> items =
                transactions.stream()
                        .map(transaction -> {

                            BigDecimal debit = BigDecimal.ZERO;
                            BigDecimal credit = BigDecimal.ZERO;

                            if (
                                    transaction.getType()
                                            == TransactionType.DEBIT
                            ) {

                                debit = transaction.getAmount();

                            } else if (
                                    transaction.getType()
                                            == TransactionType.CREDIT
                            ) {

                                credit = transaction.getAmount();
                            }

                            return new StatementItemResponse(
                                    transaction.getCreatedAt(),
                                    transaction.getReference(),
                                    transaction.getDescription(),
                                    debit,
                                    credit,
                                    transaction.getBalanceAfter()
                            );
                        })
                        .toList();

        return new StatementResponse(
                generateStatementReference(),
                Instant.now(),
                from,
                to,
                openingBalance,
                closingBalance,
                totalCredits,
                totalDebits,
                items
        );
    }

    private String generateStatementReference() {
        return "STM-" + UUID.randomUUID();
    }
}
