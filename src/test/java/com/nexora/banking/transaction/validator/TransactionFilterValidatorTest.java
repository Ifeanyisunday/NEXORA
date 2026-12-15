
package com.nexora.banking.transaction.validator;

import com.nexora.banking.transaction.dto.request.TransactionFilterRequest;
import com.nexora.banking.transaction.exception.InvalidTransactionFilterException;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransactionFilterValidatorTest {

    private final TransactionFilterValidator validator =
            new TransactionFilterValidator();

    @Test
    void validate_shouldAcceptNullFilter() {
        assertThatCode(() -> validator.validate(null))
                .doesNotThrowAnyException();
    }

    @Test
    void validate_shouldRejectNegativeMinimumAmount() {
        TransactionFilterRequest filter = createFilter(
                new BigDecimal("-10.00"),
                null,
                null,
                null
        );

        assertThatThrownBy(() -> validator.validate(filter))
                .isInstanceOf(InvalidTransactionFilterException.class)
                .hasMessage("Minimum amount cannot be negative.");
    }

    @Test
    void validate_shouldRejectNegativeMaximumAmount() {
        TransactionFilterRequest filter = createFilter(
                null,
                new BigDecimal("-10.00"),
                null,
                null
        );

        assertThatThrownBy(() -> validator.validate(filter))
                .isInstanceOf(InvalidTransactionFilterException.class)
                .hasMessage("Maximum amount cannot be negative.");
    }

    @Test
    void validate_shouldRejectMinimumAmountGreaterThanMaximumAmount() {
        TransactionFilterRequest filter = createFilter(
                new BigDecimal("5000.00"),
                new BigDecimal("1000.00"),
                null,
                null
        );

        assertThatThrownBy(() -> validator.validate(filter))
                .isInstanceOf(InvalidTransactionFilterException.class)
                .hasMessage(
                        "Minimum amount cannot be greater than maximum amount."
                );
    }

    @Test
    void validate_shouldRejectFromDateAfterToDate() {
        TransactionFilterRequest filter = createFilter(
                null,
                null,
                LocalDate.of(2026, 12, 11),
                LocalDate.of(2026, 12, 10)
        );

        assertThatThrownBy(() -> validator.validate(filter))
                .isInstanceOf(InvalidTransactionFilterException.class)
                .hasMessage("From date cannot be after to date.");
    }

    @Test
    void validate_shouldAcceptValidFilter() {
        TransactionFilterRequest filter = createFilter(
                new BigDecimal("100.00"),
                new BigDecimal("5000.00"),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 10)
        );

        assertThatCode(() -> validator.validate(filter))
                .doesNotThrowAnyException();
    }

    @Test
    void validate_shouldAcceptEqualMinimumAndMaximumAmounts() {
        TransactionFilterRequest filter = createFilter(
                new BigDecimal("100.00"),
                new BigDecimal("100.00"),
                null,
                null
        );

        assertThatCode(() -> validator.validate(filter))
                .doesNotThrowAnyException();
    }

    private TransactionFilterRequest createFilter(
            BigDecimal minAmount,
            BigDecimal maxAmount,
            LocalDate from,
            LocalDate to
    ) {
        return new TransactionFilterRequest(
                null,
                null,
                null,
                from,
                to,
                minAmount,
                maxAmount
        );
    }
}
