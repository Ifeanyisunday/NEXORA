
package com.nexora.banking.funding.service;

import com.nexora.banking.funding.dto.response.FundingResponse;
import com.nexora.banking.funding.entity.Funding;
import com.nexora.banking.funding.enums.FundingProvider;
import com.nexora.banking.funding.enums.FundingStatus;
import com.nexora.banking.funding.provider.paystack.PaystackFundingProvider;
import com.nexora.banking.funding.provider.paystack.PaystackVerifyResponse;
import com.nexora.banking.funding.repository.FundingRepository;
import com.nexora.banking.user.entity.User;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.math.RoundingMode;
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
    private final PaystackFundingProvider paystackFundingProvider;
    private final FundingConfirmationService fundingConfirmationService;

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

        // 1. Find the funding record.
        Funding funding = fundingRepository
                .findByReference(fundingReference)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Funding not found."
                        )
                );

        // 2. Enforce ownership before contacting Paystack.
        if (!Objects.equals(
                funding.getUser().getId(),
                currentUser.getId()
        )) {
            throw new IllegalArgumentException(
                    "Funding not found."
            );
        }

        // 3. Ensure this funding belongs to Paystack.
        if (funding.getProvider() != FundingProvider.PAYSTACK) {
            throw new IllegalArgumentException(
                    "Funding does not belong to Paystack."
            );
        }

        // 4. A completed funding must never be credited again.
        if (funding.getStatus() == FundingStatus.COMPLETED) {
            return FundingResponse.from(funding);
        }

        // 5. Only processing funding can be verified.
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

        // 6. Contact Paystack outside a database transaction.
        PaystackVerifyResponse response =
                paystackFundingProvider.verify(providerReference);

        PaystackVerifyResponse.Data data = response.data();

        // 7. Validate the provider's transaction identity.
        if (!funding.getReference().equals(data.reference())
                || !providerReference.equals(data.reference())) {

            throw new IllegalStateException(
                    "Paystack transaction reference does not match funding."
            );
        }

        // 8. Validate the amount in minor currency units.
        long expectedAmount = funding.getAmount()
                .setScale(2, RoundingMode.UNNECESSARY)
                .movePointRight(2)
                .longValueExact();

        if (expectedAmount != data.amount()) {
            throw new IllegalStateException(
                    "Paystack transaction amount does not match funding."
            );
        }

        // 9. Validate the currency.
        if (!funding.getCurrency().name().equals(data.currency())) {
            throw new IllegalStateException(
                    "Paystack transaction currency does not match funding."
            );
        }

        // 10. Do not credit pending, failed, or unknown payment states.
        if (!"success".equalsIgnoreCase(data.status())) {
            return FundingResponse.from(funding);
        }

        // 11. Delegate the actual financial operation.
        return fundingConfirmationService.confirmFunding(
                funding.getReference(),
                FundingProvider.PAYSTACK,
                data.reference(),
                true
        );
    }
}
