package com.nexora.banking.funding.service;

import com.nexora.banking.funding.dto.response.FundingResponse;
import com.nexora.banking.user.entity.User;

public interface FundingVerificationService {

    FundingResponse verifyFunding(
            User currentUser,
            String fundingReference
    );
}