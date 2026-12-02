
package com.nexora.banking.funding.service;

import com.nexora.banking.funding.dto.response.FundingResponse;
import com.nexora.banking.funding.entity.Funding;
import com.nexora.banking.funding.enums.FundingProvider;
import com.nexora.banking.funding.enums.FundingStatus;
import com.nexora.banking.funding.provider.paystack.PaystackFundingProvider;
import com.nexora.banking.funding.provider.paystack.PaystackVerifyResponse;
import com.nexora.banking.funding.repository.FundingRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "paystack",
        name = "enabled",
        havingValue = "true"
)
public class PaystackFundingReconciliationService {

    private final FundingRepository fundingRepository;
    private final PaystackFundingProvider paystackFundingProvider;
    private final FundingConfirmationService fundingConfirmationService;

    public FundingResponse reconcile(String fundingReference) {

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

        if (funding.getProvider() != FundingProvider.PAYSTACK) {
            throw new IllegalArgumentException(
                    "Funding does not belong to Paystack."
            );
        }

        if (funding.getStatus() == FundingStatus.COMPLETED) {
            return FundingResponse.from(funding);
        }

        if (funding.getStatus() != FundingStatus.PROCESSING) {
            throw new IllegalStateException(
                    "Only processing funding can be verified."
            );
        }

        String providerReference = funding.getProviderReference();

        if (providerReference == null || providerReference.isBlank()) {
            throw new IllegalStateException(
                    "Funding has no provider reference."
            );
        }

        // Contact Paystack outside a database transaction.
        PaystackVerifyResponse response =
                paystackFundingProvider.verify(providerReference);

        if (response == null || response.data() == null) {
            throw new IllegalStateException(
                    "Paystack returned an invalid verification response."
            );
        }

        PaystackVerifyResponse.Data data = response.data();

        // Validate both internal and provider transaction references.
        if (!funding.getReference().equals(data.reference())
                || !providerReference.equals(data.reference())) {
            throw new IllegalStateException(
                    "Paystack transaction reference does not match funding."
            );
        }

        // Convert the expected amount to Paystack's minor currency units.
        long expectedAmount = funding.getAmount()
                .setScale(2, RoundingMode.UNNECESSARY)
                .movePointRight(2)
                .longValueExact();

        if (expectedAmount != data.amount()) {
            throw new IllegalStateException(
                    "Paystack transaction amount does not match funding."
            );
        }

        if (!funding.getCurrency().name().equals(data.currency())) {
            throw new IllegalStateException(
                    "Paystack transaction currency does not match funding."
            );
        }

        // A pending or unsuccessful transaction must not credit the wallet.
        if (!"success".equalsIgnoreCase(data.status())) {
            return FundingResponse.from(funding);
        }

        // The confirmation service owns the atomic financial operation.
        return fundingConfirmationService.confirmFunding(
                funding.getReference(),
                FundingProvider.PAYSTACK,
                data.reference(),
                true
        );
    }
}
