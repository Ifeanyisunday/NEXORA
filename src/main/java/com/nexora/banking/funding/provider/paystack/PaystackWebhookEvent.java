
package com.nexora.banking.funding.provider.paystack;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PaystackWebhookEvent(
        String event,
        Data data
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
            String reference,

            @JsonProperty("transaction_date")
            String transactionDate
    ) {
    }
}
