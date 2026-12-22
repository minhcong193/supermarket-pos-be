package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record ProductInventoryCreateRequest(
        @NotNull(message = "PRODUCT_ID_NOTNULL")
        Long productId,

        Long branchId,

        @NotNull(message = "QUANTITY_ON_HAND_NOTNULL")
        BigDecimal quantityOnHand,

        @DecimalMin(value = "0.0", message = "LOW_STOCK_THRESHOLD_MIN")
        BigDecimal lowStockThreshold,

        @NotNull(message = "AVERAGE_COST_NOTNULL")
        @DecimalMin(value = "0.0", message = "AVERAGE_COST_MIN")
        BigDecimal averageCost
) {
}
