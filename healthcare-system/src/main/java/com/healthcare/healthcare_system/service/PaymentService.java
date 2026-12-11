package com.healthcare.healthcare_system.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

@Service
public class PaymentService {

    private static final Logger logger = LoggerFactory.getLogger(PaymentService.class);

    @Value("${razorpay.mode:simulated}")
    private String razorpayMode;

    @Value("${razorpay.key.id:}")
    private String keyId;

    @Value("${razorpay.key.secret:}")
    private String keySecret;

    public Map<String, Object> createOrder(Double amount, String currency) {
        String orderId = "order_rzp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        logger.info("[RAZORPAY] Creating order {} ({} {}) [mode={}]", orderId, amount, currency, razorpayMode);

        return Map.of(
            "orderId", orderId,
            "amount", amount,
            "currency", currency != null ? currency : "INR",
            "status", "created",
            "gateway", "Razorpay",
            "mode", razorpayMode
        );
    }

    public Map<String, Object> verifyPayment(String orderId, String paymentId, String signature) {
        boolean isValid;
        if ("real".equalsIgnoreCase(razorpayMode)) {
            isValid = orderId != null && paymentId != null && signature != null
                    && keySecret != null && !keySecret.isBlank()
                    && verifyHmacSha256(orderId + "|" + paymentId, signature, keySecret);
        } else {
            isValid = paymentId != null && paymentId.startsWith("pay_");
        }

        return Map.of(
            "verified", isValid,
            "paymentId", paymentId != null ? paymentId : "N/A",
            "status", isValid ? "SUCCESS" : "FAILURE",
            "mode", razorpayMode,
            "timestamp", System.currentTimeMillis()
        );
    }

    public Map<String, Object> processWebhook(Map<String, Object> webhookPayload, String signature) {
        String event = (String) webhookPayload.getOrDefault("event", "payment.captured");
        boolean signatureValid = true;
        if ("real".equalsIgnoreCase(razorpayMode)) {
            if (signature == null || signature.trim().isEmpty() || keySecret == null || keySecret.trim().isEmpty()) {
                logger.warn("[RAZORPAY WEBHOOK] Mode is REAL but signature or keySecret is missing.");
                signatureValid = false;
            } else {
                String payloadStr = String.valueOf(webhookPayload);
                signatureValid = verifyHmacSha256(payloadStr, signature, keySecret);
            }
        }

        return Map.of(
            "status", signatureValid ? "processed" : "ignored",
            "event", event,
            "mode", razorpayMode,
            "signatureValid", signatureValid,
            "timestamp", System.currentTimeMillis()
        );
    }

    private boolean verifyHmacSha256(String data, String expectedSignature, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] rawHmac = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            String computed = HexFormat.of().formatHex(rawHmac);
            return MessageDigest.isEqual(
                    computed.getBytes(StandardCharsets.UTF_8),
                    expectedSignature.getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception e) {
            logger.error("HMAC verification error: {}", e.getMessage());
            return false;
        }
    }
}
