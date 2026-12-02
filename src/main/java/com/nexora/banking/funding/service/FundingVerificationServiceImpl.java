package com.nexora.banking.funding.service;

import com.nexora.banking.funding.dto.response.FundingResponse;
import com.nexora.banking.funding.entity.Funding;
import com.nexora.banking.funding.repository.FundingRepository;
import com.nexora.banking.user.entity.User;

import lombok.RequiredArgsConstructor;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "paystack",
        name = "enabled",
        havingValue = "true"
)
public class FundingVerificationServiceImpl
        implements FundingVerificationService {

    private final FundingRepository fundingRepository;
    private final PaystackFundingReconciliationService reconciliationService;

    @Override
    public FundingResponse verifyFunding(
            User currentUser,
            String fundingReference
    ) {

        if (currentUser == null || currentUser.getId() == null) {
            throw new IllegalArgumentException(
                    "Authenticated user is required."
            );
        }

        if (fundingReference == null || fundingReference.isBlank()) {
            throw new IllegalArgumentException(
                    "Funding reference is required."
            );
        }

        Funding funding = fundingRepository
                .findByReference(fundingReference)
                .orElseThrow(() ->
                        new IllegalArgumentException("Funding not found.")
                );

        // Never allow one user to verify another user's funding.
        if (!Objects.equals(
                funding.getUser().getId(),
                currentUser.getId()
        )) {
            throw new IllegalArgumentException("Funding not found.");
        }

        // Shared service handles Paystack verification and reconciliation.
        return reconciliationService.reconcile(fundingReference);
    }
}
