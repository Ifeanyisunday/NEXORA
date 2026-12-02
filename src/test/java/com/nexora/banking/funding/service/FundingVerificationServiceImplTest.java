
package com.nexora.banking.funding.service;

import com.nexora.banking.funding.dto.response.FundingResponse;
import com.nexora.banking.funding.entity.Funding;
import com.nexora.banking.funding.enums.FundingMethod;
import com.nexora.banking.funding.enums.FundingProvider;
import com.nexora.banking.funding.enums.FundingStatus;
import com.nexora.banking.funding.repository.FundingRepository;
import com.nexora.banking.user.entity.User;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FundingVerificationServiceImplTest {

    @Mock
    private FundingRepository fundingRepository;

    @Mock
    private PaystackFundingReconciliationService reconciliationService;

    @InjectMocks
    private FundingVerificationServiceImpl fundingVerificationService;

    private User user;
    private Funding funding;
    private String fundingReference;

    @BeforeEach
    void setUp() {

        user = new User();
        user.setId(UUID.randomUUID());

        fundingReference = "FND-" + UUID.randomUUID();

        funding = Funding.builder()
                .user(user)
                .amount(new BigDecimal("500.00"))
                .currency(Currency.NGN)
                .reference(fundingReference)
                .status(FundingStatus.PROCESSING)
                .provider(FundingProvider.PAYSTACK)
                .providerReference(fundingReference)
                .method(FundingMethod.CARD)
                .build();

        funding.setId(UUID.randomUUID());
    }

    @Test
    void verifyFunding_shouldDelegateToReconciliationService() {

        FundingResponse expectedResponse = mock(FundingResponse.class);

        when(fundingRepository.findByReference(fundingReference))
                .thenReturn(Optional.of(funding));

        when(reconciliationService.reconcile(fundingReference))
                .thenReturn(expectedResponse);

        FundingResponse result =
                fundingVerificationService.verifyFunding(
                        user,
                        fundingReference
                );

        assertThat(result).isEqualTo(expectedResponse);

        verify(reconciliationService).reconcile(fundingReference);
    }

    @Test
    void verifyFunding_shouldRejectWrongOwnerBeforeReconciliation() {

        User anotherUser = new User();
        anotherUser.setId(UUID.randomUUID());

        when(fundingRepository.findByReference(fundingReference))
                .thenReturn(Optional.of(funding));

        assertThatThrownBy(
                () -> fundingVerificationService.verifyFunding(
                        anotherUser,
                        fundingReference
                )
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Funding not found.");

        verifyNoInteractions(reconciliationService);
    }

    @Test
    void verifyFunding_shouldRejectMissingFunding() {

        when(fundingRepository.findByReference(fundingReference))
                .thenReturn(Optional.empty());

        assertThatThrownBy(
                () -> fundingVerificationService.verifyFunding(
                        user,
                        fundingReference
                )
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Funding not found.");

        verifyNoInteractions(reconciliationService);
    }

    @Test
    void verifyFunding_shouldRejectNullUser() {

        assertThatThrownBy(
                () -> fundingVerificationService.verifyFunding(
                        null,
                        fundingReference
                )
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Authenticated user is required.");

        verifyNoInteractions(fundingRepository);
        verifyNoInteractions(reconciliationService);
    }

    @Test
    void verifyFunding_shouldRejectUserWithoutId() {

        User invalidUser = new User();

        assertThatThrownBy(
                () -> fundingVerificationService.verifyFunding(
                        invalidUser,
                        fundingReference
                )
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Authenticated user is required.");

        verifyNoInteractions(fundingRepository);
        verifyNoInteractions(reconciliationService);
    }

    @Test
    void verifyFunding_shouldRejectBlankReference() {

        assertThatThrownBy(
                () -> fundingVerificationService.verifyFunding(
                        user,
                        " "
                )
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Funding reference is required.");

        verifyNoInteractions(fundingRepository);
        verifyNoInteractions(reconciliationService);
    }

    @Test
    void verifyFunding_shouldPropagateReconciliationFailure() {

        when(fundingRepository.findByReference(fundingReference))
                .thenReturn(Optional.of(funding));

        when(reconciliationService.reconcile(fundingReference))
                .thenThrow(new IllegalStateException(
                        "Paystack verification failed."
                ));

        assertThatThrownBy(
                () -> fundingVerificationService.verifyFunding(
                        user,
                        fundingReference
                )
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Paystack verification failed.");

        verify(reconciliationService).reconcile(fundingReference);
    }

    @Test
    void verifyFunding_shouldNotReconcileAnotherProviderFunding() {

        Funding mockFunding = Funding.builder()
                .user(user)
                .amount(new BigDecimal("500.00"))
                .currency(Currency.NGN)
                .reference(fundingReference)
                .status(FundingStatus.PROCESSING)
                .provider(FundingProvider.MOCK)
                .providerReference(fundingReference)
                .method(FundingMethod.CARD)
                .build();

        when(fundingRepository.findByReference(fundingReference))
                .thenReturn(Optional.of(mockFunding));

        // The ownership service delegates provider validation to
        // the reconciliation service. It does not validate providers itself.
        when(reconciliationService.reconcile(fundingReference))
                .thenThrow(new IllegalArgumentException(
                        "Funding does not belong to Paystack."
                ));

        assertThatThrownBy(
                () -> fundingVerificationService.verifyFunding(
                        user,
                        fundingReference
                )
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Funding does not belong to Paystack.");

        verify(reconciliationService).reconcile(fundingReference);
    }

    @Test
    void verifyFunding_shouldDelegateAlreadyCompletedFunding() {

        funding.markCompleted(Instant.now());

        when(fundingRepository.findByReference(fundingReference))
                .thenReturn(Optional.of(funding));

        FundingResponse expectedResponse = mock(FundingResponse.class);

        when(reconciliationService.reconcile(fundingReference))
                .thenReturn(expectedResponse);

        FundingResponse result =
                fundingVerificationService.verifyFunding(
                        user,
                        fundingReference
                );

        assertThat(result).isEqualTo(expectedResponse);

        verify(reconciliationService).reconcile(fundingReference);
    }
}
