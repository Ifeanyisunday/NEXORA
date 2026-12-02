
package com.nexora.banking.funding.service;

import com.nexora.banking.funding.dto.response.FundingResponse;
import com.nexora.banking.funding.entity.Funding;
import com.nexora.banking.funding.enums.FundingMethod;
import com.nexora.banking.funding.enums.FundingProvider;
import com.nexora.banking.funding.enums.FundingStatus;
import com.nexora.banking.funding.provider.paystack.PaystackFundingProvider;
import com.nexora.banking.funding.provider.paystack.PaystackVerifyResponse;
import com.nexora.banking.funding.repository.FundingRepository;
import com.nexora.banking.wallet.enums.Currency;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaystackFundingReconciliationServiceTest {

    @Mock
    private FundingRepository fundingRepository;

    @Mock
    private PaystackFundingProvider paystackFundingProvider;

    @Mock
    private FundingConfirmationService fundingConfirmationService;

    @InjectMocks
    private PaystackFundingReconciliationService reconciliationService;

    private Funding funding;
    private String fundingReference;
    private String providerReference;

    @BeforeEach
    void setUp() {

        fundingReference = "FND-" + UUID.randomUUID();
        providerReference = fundingReference;

        funding = Funding.builder()
                .amount(new BigDecimal("500.00"))
                .currency(Currency.NGN)
                .reference(fundingReference)
                .status(FundingStatus.PROCESSING)
                .provider(FundingProvider.PAYSTACK)
                .providerReference(providerReference)
                .method(FundingMethod.CARD)
                .build();

        funding.setId(UUID.randomUUID());
    }

    @Test
    void reconcile_shouldConfirmSuccessfulPayment() {

        FundingResponse completedResponse = mock(FundingResponse.class);

        when(fundingRepository.findByReference(fundingReference))
                .thenReturn(Optional.of(funding));

        when(paystackFundingProvider.verify(providerReference))
                .thenReturn(successfulResponse());

        when(fundingConfirmationService.confirmFunding(
                fundingReference,
                FundingProvider.PAYSTACK,
                providerReference,
                true
        )).thenReturn(completedResponse);

        FundingResponse result =
                reconciliationService.reconcile(fundingReference);

        assertThat(result).isEqualTo(completedResponse);

        verify(paystackFundingProvider).verify(providerReference);

        verify(fundingConfirmationService).confirmFunding(
                fundingReference,
                FundingProvider.PAYSTACK,
                providerReference,
                true
        );
    }

    @Test
    void reconcile_shouldNotConfirmPendingPayment() {

        PaystackVerifyResponse response = new PaystackVerifyResponse(
                true,
                "Verification successful",
                new PaystackVerifyResponse.Data(
                        "pending",
                        providerReference,
                        50000,
                        "NGN",
                        "Pending"
                )
        );

        when(fundingRepository.findByReference(fundingReference))
                .thenReturn(Optional.of(funding));

        when(paystackFundingProvider.verify(providerReference))
                .thenReturn(response);

        FundingResponse result =
                reconciliationService.reconcile(fundingReference);

        assertThat(result.status()).isEqualTo(FundingStatus.PROCESSING);

        verify(fundingConfirmationService, never())
                .confirmFunding(
                        anyString(),
                        any(),
                        anyString(),
                        anyBoolean()
                );
    }

    @Test
    void reconcile_shouldRejectWrongProvider() {

        Funding mockFunding = Funding.builder()
                .amount(new BigDecimal("500.00"))
                .currency(Currency.NGN)
                .reference(fundingReference)
                .status(FundingStatus.PROCESSING)
                .provider(FundingProvider.MOCK)
                .providerReference(providerReference)
                .method(FundingMethod.CARD)
                .build();

        when(fundingRepository.findByReference(fundingReference))
                .thenReturn(Optional.of(mockFunding));

        assertThatThrownBy(
                () -> reconciliationService.reconcile(fundingReference)
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Funding does not belong to Paystack.");

        verifyNoInteractions(paystackFundingProvider);
        verifyNoInteractions(fundingConfirmationService);
    }

    @Test
    void reconcile_shouldRejectMismatchedAmount() {

        PaystackVerifyResponse response = new PaystackVerifyResponse(
                true,
                "Verification successful",
                new PaystackVerifyResponse.Data(
                        "success",
                        providerReference,
                        100000,
                        "NGN",
                        "Approved"
                )
        );

        when(fundingRepository.findByReference(fundingReference))
                .thenReturn(Optional.of(funding));

        when(paystackFundingProvider.verify(providerReference))
                .thenReturn(response);

        assertThatThrownBy(
                () -> reconciliationService.reconcile(fundingReference)
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(
                        "Paystack transaction amount does not match funding."
                );

        verify(fundingConfirmationService, never())
                .confirmFunding(
                        anyString(),
                        any(),
                        anyString(),
                        anyBoolean()
                );
    }

    @Test
    void reconcile_shouldRejectMismatchedCurrency() {

        PaystackVerifyResponse response = new PaystackVerifyResponse(
                true,
                "Verification successful",
                new PaystackVerifyResponse.Data(
                        "success",
                        providerReference,
                        50000,
                        "USD",
                        "Approved"
                )
        );

        when(fundingRepository.findByReference(fundingReference))
                .thenReturn(Optional.of(funding));

        when(paystackFundingProvider.verify(providerReference))
                .thenReturn(response);

        assertThatThrownBy(
                () -> reconciliationService.reconcile(fundingReference)
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(
                        "Paystack transaction currency does not match funding."
                );

        verify(fundingConfirmationService, never())
                .confirmFunding(
                        anyString(),
                        any(),
                        anyString(),
                        anyBoolean()
                );
    }

    @Test
    void reconcile_shouldRejectMismatchedReference() {

        PaystackVerifyResponse response = new PaystackVerifyResponse(
                true,
                "Verification successful",
                new PaystackVerifyResponse.Data(
                        "success",
                        "DIFFERENT-REFERENCE",
                        50000,
                        "NGN",
                        "Approved"
                )
        );

        when(fundingRepository.findByReference(fundingReference))
                .thenReturn(Optional.of(funding));

        when(paystackFundingProvider.verify(providerReference))
                .thenReturn(response);

        assertThatThrownBy(
                () -> reconciliationService.reconcile(fundingReference)
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(
                        "Paystack transaction reference does not match funding."
                );

        verify(fundingConfirmationService, never())
                .confirmFunding(
                        anyString(),
                        any(),
                        anyString(),
                        anyBoolean()
                );
    }

    @Test
    void reconcile_shouldReturnCompletedFundingWithoutCallingPaystack() {

        funding.markCompleted(Instant.now());

        when(fundingRepository.findByReference(fundingReference))
                .thenReturn(Optional.of(funding));

        FundingResponse result =
                reconciliationService.reconcile(fundingReference);

        assertThat(result.status()).isEqualTo(FundingStatus.COMPLETED);

        verifyNoInteractions(paystackFundingProvider);
        verifyNoInteractions(fundingConfirmationService);
    }

    @Test
    void reconcile_shouldRejectMissingFunding() {

        when(fundingRepository.findByReference(fundingReference))
                .thenReturn(Optional.empty());

        assertThatThrownBy(
                () -> reconciliationService.reconcile(fundingReference)
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Funding not found.");

        verifyNoInteractions(paystackFundingProvider);
        verifyNoInteractions(fundingConfirmationService);
    }

    @Test
    void reconcile_shouldPropagatePaystackFailure() {

        when(fundingRepository.findByReference(fundingReference))
                .thenReturn(Optional.of(funding));

        when(paystackFundingProvider.verify(providerReference))
                .thenThrow(new IllegalStateException(
                        "Paystack verification failed."
                ));

        assertThatThrownBy(
                () -> reconciliationService.reconcile(fundingReference)
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Paystack verification failed.");

        verify(fundingConfirmationService, never())
                .confirmFunding(
                        anyString(),
                        any(),
                        anyString(),
                        anyBoolean()
                );
    }

    private PaystackVerifyResponse successfulResponse() {

        return new PaystackVerifyResponse(
                true,
                "Verification successful",
                new PaystackVerifyResponse.Data(
                        "success",
                        providerReference,
                        50000,
                        "NGN",
                        "Approved"
                )
        );
    }
}
