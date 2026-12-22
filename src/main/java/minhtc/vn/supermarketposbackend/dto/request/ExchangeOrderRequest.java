package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Mục 10.2: Đổi hàng = 1 phiếu trả + 1 đơn mới trong cùng 1 giao dịch.
 */
public record ExchangeOrderRequest(
        @NotNull(message = "BAD_REQUEST")
        @Valid
        ReturnOrderCreateRequest returnPart,

        @NotNull(message = "BAD_REQUEST")
        @Valid
        SaleOrderCreateRequest newOrderPart,

        @Valid
        List<SaleOrderCreateRequest.PaymentRequest> additionalPayments,

        String idempotencyKey
) {
}