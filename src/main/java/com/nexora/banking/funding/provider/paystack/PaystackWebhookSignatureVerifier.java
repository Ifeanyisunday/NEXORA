package com.nexora.banking.funding.provider.paystack;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;


@ConditionalOnProperty(
        prefix = "paystack",
        name = "enabled",
        havingValue = "true"
)
@Component
public class PaystackWebhookSignatureVerifier {

    private static final String HMAC_SHA512 = "HmacSHA512";

    private final PaystackProperties properties;

    public PaystackWebhookSignatureVerifier(
            PaystackProperties properties
    ) {
        this.properties = properties;
    }

    public boolean isValid(String rawBody, String signature) {

        if (rawBody == null || signature == null
                || signature.isBlank()) {
            return false;
        }

        String secretKey = properties.getSecretKey();

        if (secretKey == null || secretKey.isBlank()) {
            return false;
        }

        try {
            Mac mac = Mac.getInstance(HMAC_SHA512);

            SecretKeySpec secretKeySpec = new SecretKeySpec(
                    secretKey.getBytes(StandardCharsets.UTF_8),
                    HMAC_SHA512
            );

            mac.init(secretKeySpec);

            byte[] calculatedHash = mac.doFinal(
                    rawBody.getBytes(StandardCharsets.UTF_8)
            );

            byte[] receivedHash = HexFormat.of().parseHex(signature);

            return MessageDigest.isEqual(
                    calculatedHash,
                    receivedHash
            );

        } catch (Exception exception) {
            return false;
        }
    }
}
