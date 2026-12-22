package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record SaleStockDeductRequest(
        Long branchId,

        String orderCode,

        @NotEmpty(message = "BAD_REQUEST")
        @Valid
        List<OrderStockCheckRequest.LineItem> items
) {
}
