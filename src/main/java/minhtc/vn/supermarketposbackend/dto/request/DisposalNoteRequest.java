package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public record DisposalNoteRequest(
        Long branchId,

        @NotBlank(message = "DISPOSAL_REASON_REQUIRED")
        String reason,

        @NotEmpty(message = "BAD_REQUEST")
        @Valid
        List<ItemRequest> items,

        /** true -> gửi duyệt và giữ tồn ngay khi tạo */
        Boolean submitImmediately,

        String idempotencyKey,

        Long version
) {
    public record ItemRequest(
            @NotNull(message = "PRODUCT_ID_NOTNULL")
            Long productId,

            @NotNull(message = "NOT_EXISTS_PRODUCT_UNIT_ID")
            Long productUnitId,

            @NotNull(message = "QUANTITY_POSITIVE")
            @DecimalMin(value = "0.001", message = "QUANTITY_POSITIVE")
            BigDecimal quantity
    ) {
    }
}