
package com.nexora.banking.transaction.specification;

import com.nexora.banking.transaction.dto.request.TransactionFilterRequest;
import com.nexora.banking.transaction.entity.Transaction;
import com.nexora.banking.transaction.enums.TransactionCategory;
import com.nexora.banking.transaction.enums.TransactionStatus;
import com.nexora.banking.transaction.enums.TransactionType;

import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

public final class TransactionSpecification {

    private TransactionSpecification() {
    }

    public static Specification<Transaction> filter(
            UUID walletId,
            TransactionFilterRequest filter
    ) {
        return Specification
                .where(walletEquals(walletId))
                .and(typeEquals(filter.type()))
                .and(categoryEquals(filter.category()))
                .and(statusEquals(filter.status()))
                .and(createdAfter(filter.from()))
                .and(createdBeforeExclusive(filter.to()))
                .and(minAmount(filter.minAmount()))
                .and(maxAmount(filter.maxAmount()));
    }

    private static Specification<Transaction> walletEquals(
            UUID walletId
    ) {
        return (root, query, cb) ->
                cb.equal(root.get("wallet").get("id"), walletId);
    }

    private static Specification<Transaction> typeEquals(
            TransactionType type
    ) {
        if (type == null) {
            return null;
        }

        return (root, query, cb) ->
                cb.equal(root.get("type"), type);
    }

    private static Specification<Transaction> categoryEquals(
            TransactionCategory category
    ) {
        if (category == null) {
            return null;
        }

        return (root, query, cb) ->
                cb.equal(root.get("category"), category);
    }

    private static Specification<Transaction> statusEquals(
            TransactionStatus status
    ) {
        if (status == null) {
            return null;
        }

        return (root, query, cb) ->
                cb.equal(root.get("status"), status);
    }

    private static Specification<Transaction> createdAfter(
            LocalDate from
    ) {
        if (from == null) {
            return null;
        }

        Instant fromInstant = from
                .atStartOfDay()
                .toInstant(ZoneOffset.UTC);

        return (root, query, cb) ->
                cb.greaterThanOrEqualTo(
                        root.get("createdAt"),
                        fromInstant
                );
    }

    /*
     * Exclusive upper boundary.
     *
     * A request ending on March 31 includes transactions
     * before April 1 at 00:00:00 UTC.
     */
    private static Specification<Transaction> createdBeforeExclusive(
            LocalDate to
    ) {
        if (to == null) {
            return null;
        }

        Instant toInstant = to
                .plusDays(1)
                .atStartOfDay()
                .toInstant(ZoneOffset.UTC);

        return (root, query, cb) ->
                cb.lessThan(
                        root.get("createdAt"),
                        toInstant
                );
    }

    private static Specification<Transaction> minAmount(
            BigDecimal amount
    ) {
        if (amount == null) {
            return null;
        }

        return (root, query, cb) ->
                cb.greaterThanOrEqualTo(
                        root.get("amount"),
                        amount
                );
    }

    private static Specification<Transaction> maxAmount(
            BigDecimal amount
    ) {
        if (amount == null) {
            return null;
        }

        return (root, query, cb) ->
                cb.lessThanOrEqualTo(
                        root.get("amount"),
                        amount
                );
    }
}