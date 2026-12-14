
package com.nexora.banking.transaction.specification;

import com.nexora.banking.transaction.dto.request.TransactionFilterRequest;
import com.nexora.banking.transaction.entity.Transaction;
import com.nexora.banking.transaction.enums.TransactionCategory;
import com.nexora.banking.transaction.enums.TransactionStatus;
import com.nexora.banking.transaction.enums.TransactionType;
import com.nexora.banking.transaction.repository.TransactionRepository;
import com.nexora.banking.user.entity.User;
import com.nexora.banking.user.repository.UserRepository;
import com.nexora.banking.wallet.entity.Wallet;
import com.nexora.banking.wallet.enums.Currency;
import com.nexora.banking.wallet.enums.WalletStatus;
import com.nexora.banking.wallet.repository.WalletRepository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class TransactionSpecificationIntegrationTest {

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void filter_shouldIncludeEndDateButExcludeFollowingMidnight() {

        // Arrange: create an isolated user and wallet.
        Wallet wallet = createWallet();

        Transaction startOfDay = createTransaction(
                wallet,
                "TXN-START-" + UUID.randomUUID()
        );

        Transaction endOfDay = createTransaction(
                wallet,
                "TXN-END-" + UUID.randomUUID()
        );

        Transaction followingMidnight = createTransaction(
                wallet,
                "TXN-NEXT-DAY-" + UUID.randomUUID()
        );

        // Assign exact timestamps directly in PostgreSQL.
        updateCreatedAt(
                startOfDay,
                Instant.parse("2026-12-10T00:00:00Z")
        );

        updateCreatedAt(
                endOfDay,
                Instant.parse("2026-12-10T23:59:59Z")
        );

        updateCreatedAt(
                followingMidnight,
                Instant.parse("2026-12-11T00:00:00Z")
        );

        TransactionFilterRequest filter =
                new TransactionFilterRequest(
                        null,
                        null,
                        null,
                        LocalDate.of(2026, 12, 10),
                        LocalDate.of(2026, 12, 10),
                        null,
                        null
                );

        // Act: execute the actual JPA specification against PostgreSQL.
        List<Transaction> results = transactionRepository.findAll(
                TransactionSpecification.filter(wallet.getId(), filter)
        );

        // Assert: both transactions on December 10 are included.
        assertThat(results)
                .extracting(Transaction::getReference)
                .containsExactlyInAnyOrder(
                        startOfDay.getReference(),
                        endOfDay.getReference()
                );

        // The transaction at December 11 midnight must be excluded.
        assertThat(results)
                .extracting(Transaction::getReference)
                .doesNotContain(followingMidnight.getReference());
    }

    private Wallet createWallet() {

        String uniqueId = UUID.randomUUID().toString();

        User user = new User();
        user.setEmail("transaction-test-" + uniqueId + "@example.com");
        user.setPasswordHash("integration-test-hash");

        User persistedUser = userRepository.saveAndFlush(user);

        Wallet wallet = Wallet.builder()
                .user(persistedUser)
                .balance(new BigDecimal("1000.00"))
                .accountNumber(
                        "9" + UUID.randomUUID()
                                .toString()
                                .replace("-", "")
                                .substring(0, 9)
                )
                .currency(Currency.NGN)
                .status(WalletStatus.ACTIVE)
                .build();

        return walletRepository.saveAndFlush(wallet);
    }

    private Transaction createTransaction(
            Wallet wallet,
            String reference
    ) {

        Transaction transaction = Transaction.builder()
                .wallet(wallet)
                .type(TransactionType.CREDIT)
                .category(TransactionCategory.DEPOSIT)
                .amount(new BigDecimal("100.00"))
                .balanceBefore(new BigDecimal("1000.00"))
                .balanceAfter(new BigDecimal("1100.00"))
                .reference(reference)
                .description("Transaction date boundary test")
                .status(TransactionStatus.COMPLETED)
                .build();

        return transactionRepository.saveAndFlush(transaction);
    }

    private void updateCreatedAt(
            Transaction transaction,
            Instant timestamp
    ) {
        jdbcTemplate.update(
                """
                UPDATE transactions
                SET created_at = ?
                WHERE id = ?
                """,
                Timestamp.from(timestamp),
                transaction.getId()
        );
    }
}
