package com.nexora.banking.funding.provider.paystack;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PaystackVerifyResponse(
        boolean status,
        String message,
        Data data
) {

    public record Data(
            String status,
            String reference,
            long amount,
            String currency,

            @JsonProperty("gateway_response")
            String gatewayResponse
    ) {
    }
}