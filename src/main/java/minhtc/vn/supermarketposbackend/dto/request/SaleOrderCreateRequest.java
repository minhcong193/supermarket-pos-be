package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import minhtc.vn.supermarketposbackend.enums.DiscountType;
import minhtc.vn.supermarketposbackend.enums.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SaleOrderCreateRequest(
        Long branchId,
        Long customerId,

        @NotEmpty(message = "BAD_REQUEST")
        @Valid
        List<ItemRequest> items,

        DiscountType orderDiscountType,

        @Min(value = 0, message = "BAD_REQUEST")
        Long orderDiscountValue,

        /** Nếu client gửi lên, server đối chiếu; lệch -> 409 PRICE_MISMATCH */
        Long clientExpectedTotal,

        @Valid
        List<PaymentRequest> payments,

        /** R-GD-03: UUID chống tạo trùng (24h) */
        String idempotencyKey,

        /** R-GD-09: thời điểm bấm thanh toán khi mất mạng (giới hạn 24h) */
        LocalDateTime offlineSoldAt,

        String note
) {
    public record ItemRequest(
            @NotNull(message = "PRODUCT_ID_NOTNULL")
            Long productId,

            @NotNull(message = "NOT_EXISTS_PRODUCT_UNIT_ID")
            Long productUnitId,

            @NotNull(message = "QUANTITY_POSITIVE")
            @DecimalMin(value = "0.001", message = "QUANTITY_POSITIVE")
            BigDecimal quantity,

            /** Sửa tay đơn giá -> cần quyền order.update */
            @Min(value = 0, message = "BAD_REQUEST")
            Long overrideUnitPrice,

            DiscountType discountType,

            @Min(value = 0, message = "BAD_REQUEST")
            Long discountValue,

            /** Thuế suất sản phẩm: 0, 5, 8 hoặc 10 (%) */
            @Min(value = 0, message = "BAD_REQUEST")
            Integer taxRate
    ) {
    }

    public record PaymentRequest(
            @NotNull(message = "BAD_REQUEST")
            PaymentMethod method,

            @NotNull(message = "BAD_REQUEST")
            @Min(value = 0, message = "BAD_REQUEST")
            Long amount,

            String reference
    ) {
    }
}