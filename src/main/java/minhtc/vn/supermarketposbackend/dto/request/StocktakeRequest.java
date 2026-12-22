package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public record StocktakeRequest(
        Long branchId,

        @NotEmpty(message = "BAD_REQUEST")
        @Valid
        List<ItemRequest> items,

        String note,

        String idempotencyKey,

        Long version
) {
    public record ItemRequest(
            @NotNull(message = "PRODUCT_ID_NOTNULL")
            Long productId,

            @NotNull(message = "BAD_REQUEST")
            @DecimalMin(value = "0.0", message = "BAD_REQUEST")
            BigDecimal countedBaseQuantity
    ) {
    }
}