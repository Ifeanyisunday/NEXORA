
package com.nexora.banking.funding.controller;

import com.nexora.banking.funding.dto.request.CreateFundingRequest;
import com.nexora.banking.funding.dto.response.FundingResponse;
import com.nexora.banking.funding.provider.paystack.PaystackWebhookService;
import com.nexora.banking.funding.service.FundingService;
import com.nexora.banking.funding.service.FundingVerificationService;
import com.nexora.banking.user.entity.User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/fundings")
@RequiredArgsConstructor
@Validated
public class FundingController {

    private final FundingService fundingService;

    private final ObjectProvider<FundingVerificationService>
            fundingVerificationServiceProvider;

    private final ObjectProvider<PaystackWebhookService>
            paystackWebhookServiceProvider;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FundingResponse initiateFunding(
            @AuthenticationPrincipal User currentUser,
            @RequestHeader("Idempotency-Key")
            @NotBlank(message = "Idempotency-Key header is required")
            @Size(max = 100, message = "Idempotency-Key must not exceed 100 characters")
            String idempotencyKey,
            @Valid @RequestBody CreateFundingRequest request
    ) {
        return fundingService.initiateFunding(
                currentUser,
                request,
                idempotencyKey
        );
    }

    @PostMapping("/{reference}/verify")
    public FundingResponse verifyFunding(
            @AuthenticationPrincipal User currentUser,
            @PathVariable
            @NotBlank(message = "Funding reference is required")
            String reference
    ) {
        FundingVerificationService verificationService =
                fundingVerificationServiceProvider.getIfAvailable();

        if (verificationService == null) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Paystack funding is not enabled."
            );
        }

        return verificationService.verifyFunding(currentUser, reference);
    }

    @PostMapping(
            value = "/paystack/webhook",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> handlePaystackWebhook(
            @RequestBody String rawBody,
            @RequestHeader(
                    name = "x-paystack-signature",
                    required = false
            ) String signature
    ) {
        PaystackWebhookService webhookService =
                paystackWebhookServiceProvider.getIfAvailable();

        if (webhookService == null) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Paystack integration is not enabled."
            );
        }

        webhookService.handleWebhook(rawBody, signature);

        return ResponseEntity.ok().build();
    }
}
