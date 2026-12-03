
package com.nexora.banking.funding.provider.paystack;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexora.banking.funding.entity.Funding;
import com.nexora.banking.funding.enums.FundingProvider;
import com.nexora.banking.funding.repository.FundingRepository;
import com.nexora.banking.funding.service.PaystackFundingReconciliationService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaystackWebhookServiceTest {

    @Mock
    private PaystackWebhookSignatureVerifier signatureVerifier;

    @Mock
    private FundingRepository fundingRepository;

    @Mock
    private PaystackFundingReconciliationService reconciliationService;

    private PaystackWebhookService webhookService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        webhookService = new PaystackWebhookService(
                signatureVerifier,
                objectMapper,
                fundingRepository,
                reconciliationService
        );
    }

    @Test
    void shouldRejectInvalidSignature() {
        String rawBody = """
                {"event":"charge.success","data":{"reference":"PAY-123"}}
                """;

        when(signatureVerifier.isValid(rawBody, "invalid-signature"))
                .thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> webhookService.handleWebhook(
                        rawBody,
                        "invalid-signature"
                )
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());

        verifyNoInteractions(
                fundingRepository,
                reconciliationService
        );
    }

    @Test
    void shouldRejectMalformedJson() {
        String rawBody = "{invalid-json";

        when(signatureVerifier.isValid(rawBody, "valid-signature"))
                .thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> webhookService.handleWebhook(
                        rawBody,
                        "valid-signature"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verifyNoInteractions(
                fundingRepository,
                reconciliationService
        );
    }

    @Test
    void shouldIgnoreUnsupportedEventTypes() {
        String rawBody = """
                {"event":"transfer.success","data":{"reference":"PAY-123"}}
                """;

        when(signatureVerifier.isValid(rawBody, "valid-signature"))
                .thenReturn(true);

        webhookService.handleWebhook(rawBody, "valid-signature");

        verifyNoInteractions(
                fundingRepository,
                reconciliationService
        );
    }

    @Test
    void shouldRejectSuccessfulEventWithoutReference() {
        String rawBody = """
                {"event":"charge.success","data":{}}
                """;

        when(signatureVerifier.isValid(rawBody, "valid-signature"))
                .thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> webhookService.handleWebhook(
                        rawBody,
                        "valid-signature"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verifyNoInteractions(
                fundingRepository,
                reconciliationService
        );
    }

    @Test
    void shouldReturnNotFoundWhenFundingDoesNotExist() {
        String rawBody = """
                {"event":"charge.success","data":{"reference":"PAY-123"}}
                """;

        when(signatureVerifier.isValid(rawBody, "valid-signature"))
                .thenReturn(true);

        when(fundingRepository.findByProviderAndProviderReference(
                FundingProvider.PAYSTACK,
                "PAY-123"
        )).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> webhookService.handleWebhook(
                        rawBody,
                        "valid-signature"
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verifyNoInteractions(reconciliationService);
    }

    @Test
    void shouldReconcileFundingWhenValidSuccessfulEventIsReceived() {
        String rawBody = """
                {"event":"charge.success","data":{"reference":"PAY-123"}}
                """;

        Funding funding = mock(Funding.class);

        when(signatureVerifier.isValid(rawBody, "valid-signature"))
                .thenReturn(true);

        when(fundingRepository.findByProviderAndProviderReference(
                FundingProvider.PAYSTACK,
                "PAY-123"
        )).thenReturn(Optional.of(funding));

        when(funding.getReference()).thenReturn("NEXORA-123");

        webhookService.handleWebhook(rawBody, "valid-signature");

        verify(reconciliationService).reconcile("NEXORA-123");
    }
}
