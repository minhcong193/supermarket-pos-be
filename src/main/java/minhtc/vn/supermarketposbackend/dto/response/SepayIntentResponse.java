package minhtc.vn.supermarketposbackend.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import minhtc.vn.supermarketposbackend.enums.SepayPaymentStatus;

import java.time.LocalDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SepayIntentResponse(
        String paymentCode,
        SepayPaymentStatus status,
        Long amount,
        Long amountIn,
        String bankCode,
        String accountNumber,
        String accountName,
        String qrUrl,
        LocalDateTime expiresAt,
        String referenceCode,
        LocalDateTime paidAt,
        Long orderId,
        SaleOrderResponse order,
        String errorMessage
) {
}
