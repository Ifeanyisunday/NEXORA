
package com.nexora.banking.funding.provider.paystack;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexora.banking.funding.entity.Funding;
import com.nexora.banking.funding.enums.FundingProvider;
import com.nexora.banking.funding.repository.FundingRepository;
import com.nexora.banking.funding.service.PaystackFundingReconciliationService;

import lombok.RequiredArgsConstructor;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "paystack",
        name = "enabled",
        havingValue = "true"
)
public class PaystackWebhookService {

    private final PaystackWebhookSignatureVerifier signatureVerifier;
    private final ObjectMapper objectMapper;
    private final FundingRepository fundingRepository;
    private final PaystackFundingReconciliationService reconciliationService;

    public void handleWebhook(String rawBody, String signature) {

        // 1. Verify the signature before trusting or parsing the payload.
        if (!signatureVerifier.isValid(rawBody, signature)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid Paystack webhook signature."
            );
        }

        // 2. Parse the verified JSON payload.
        PaystackWebhookEvent event;

        try {
            event = objectMapper.readValue(
                    rawBody,
                    PaystackWebhookEvent.class
            );
        } catch (JsonProcessingException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid Paystack webhook payload."
            );
        }

        if (event == null || event.event() == null || event.event().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Paystack webhook event is missing."
            );
        }

        // 3. We only process successful charge notifications.
        // Other Paystack event types are acknowledged without action.
        if (!"charge.success".equals(event.event())) {
            return;
        }

        if (event.data() == null
                || event.data().reference() == null
                || event.data().reference().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Paystack transaction reference is missing."
            );
        }

        String providerReference = event.data().reference();

        // 4. Find the Nexora funding using the provider reference.
        Funding funding = fundingRepository
                .findByProviderAndProviderReference(
                        FundingProvider.PAYSTACK,
                        providerReference
                )
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Funding not found."
                        )
                );

        // 5. Independently verify the transaction with Paystack.
        // Reconciliation performs the amount, currency, reference,
        // and transaction-status checks before any wallet credit.
        reconciliationService.reconcile(funding.getReference());
    }
}
