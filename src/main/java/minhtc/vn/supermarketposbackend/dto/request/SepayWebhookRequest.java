package minhtc.vn.supermarketposbackend.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Payload JSON do SePay bắn sang Webhook khi có biến động số dư.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SepayWebhookRequest(
        Long id,
        String gateway,
        String transactionDate,
        String accountNumber,
        String subAccount,
        String code,
        String content,
        String transferType,
        Long transferAmount,
        Long accumulated,
        String referenceCode,
        String description
) {
}
