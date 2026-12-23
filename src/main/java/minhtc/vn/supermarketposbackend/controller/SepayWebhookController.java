package minhtc.vn.supermarketposbackend.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.config.SepayProperties;
import minhtc.vn.supermarketposbackend.dto.request.SepayWebhookRequest;
import minhtc.vn.supermarketposbackend.service.SepayPaymentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/webhooks/sepay")
@RequiredArgsConstructor
@Slf4j
public class SepayWebhookController {

    private final SepayProperties sepayProperties;
    private final SepayPaymentService sepayPaymentService;

    @PostMapping
    public ResponseEntity<Map<String, Object>> receiveWebhook(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody SepayWebhookRequest payload) {
        if (!isValidApiKey(authorization)) {
            log.warn("Từ chối SePay webhook: sai hoặc thiếu Authorization Apikey");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "message", "Invalid SePay API Key"));
        }

        sepayPaymentService.handleWebhook(payload);
        return ResponseEntity.ok(Map.of("success", true));
    }

    private boolean isValidApiKey(String authorization) {
        String configuredKey = sepayProperties.getWebhookApiKey();
        if (configuredKey == null || configuredKey.isBlank() || authorization == null) {
            return false;
        }
        String trimmed = authorization.trim();
        if (trimmed.length() < 7 || !trimmed.regionMatches(true, 0, "Apikey ", 0, 7)) {
            return false;
        }
        String providedKey = trimmed.substring(7).trim();
        return MessageDigest.isEqual(
                providedKey.getBytes(StandardCharsets.UTF_8),
                configuredKey.trim().getBytes(StandardCharsets.UTF_8)
        );
    }
}
