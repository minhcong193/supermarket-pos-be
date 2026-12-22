package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public record OrderStockCheckRequest(
        Long branchId,

        @NotEmpty(message = "BAD_REQUEST")
        @Valid
        List<LineItem> items
) {
    public record LineItem(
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
