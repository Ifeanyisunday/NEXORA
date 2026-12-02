
package com.nexora.banking.funding.provider.paystack;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PaystackWebhookSignatureVerifierTest {

    private static final String TEST_SECRET =
            "test_secret_key_do_not_use_in_production";

    private PaystackWebhookSignatureVerifier verifier;

    @BeforeEach
    void setUp() {
        PaystackProperties properties = new PaystackProperties();
        properties.setSecretKey(TEST_SECRET);

        verifier = new PaystackWebhookSignatureVerifier(properties);
    }

    @Test
    void shouldAcceptValidSignature() {
        String rawBody = """
                {"event":"charge.success","data":{"reference":"FND-001"}}
                """;

        String signature = sign(rawBody);

        assertTrue(verifier.isValid(rawBody, signature));
    }

    @Test
    void shouldRejectTamperedPayload() {
        String originalBody = """
                {"event":"charge.success","data":{"reference":"FND-001"}}
                """;

        String signature = sign(originalBody);

        String tamperedBody = """
                {"event":"charge.success","data":{"reference":"FND-002"}}
                """;

        assertFalse(verifier.isValid(tamperedBody, signature));
    }

    @Test
    void shouldRejectMissingSignature() {
        assertFalse(verifier.isValid("{}", null));
    }

    @Test
    void shouldRejectMalformedSignature() {
        assertFalse(verifier.isValid("{}", "not-a-hex-signature"));
    }

    private String sign(String rawBody) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");

            mac.init(new SecretKeySpec(
                    TEST_SECRET.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA512"
            ));

            byte[] hash = mac.doFinal(
                    rawBody.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
