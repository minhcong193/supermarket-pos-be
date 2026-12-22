package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public record ReturnOrderCreateRequest(
        Long originalOrderId,
        String originalOrderCode,
        Long branchId,

        @NotEmpty(message = "BAD_REQUEST")
        @Valid
        List<ReturnItemRequest> items,

        String reason,
        String idempotencyKey
) {
    public record ReturnItemRequest(
            @NotNull(message = "BAD_REQUEST")
            Long originalOrderItemId,

            @NotNull(message = "QUANTITY_POSITIVE")
            @DecimalMin(value = "0.001", message = "QUANTITY_POSITIVE")
            BigDecimal quantity,

            /** R-TH-07: Đánh dấu hàng lỗi -> hệ thống tự tạo phiếu xuất hủy chờ duyệt */
            Boolean defective
    ) {
    }
}