package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * HH-01: Chỉ Admin được sửa tay giá vốn và bắt buộc nhập lý do.
 */
public record ProductCostUpdateRequest(
        @NotNull(message = "PRODUCT_ID_NOTNULL")
        Long productId,

        Long branchId,

        @NotNull(message = "AVERAGE_COST_NOTNULL")
        @DecimalMin(value = "0.0", message = "AVERAGE_COST_MIN")
        BigDecimal averageCost,

        @NotBlank(message = "COST_UPDATE_REASON_BLANK")
        String reason,

        Long version
) {
}
