package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductUpdateRequest(
        @NotBlank(message = "PRODUCT_NAME_BLANK")
        @Size(min = 3, max = 200, message = "PRODUCT_NAME_LENGTH")
        String name,

        String description,

        Boolean allowFractionalSale,

        Boolean trackInventory,

        Long groupId,

        Boolean active,

        @Positive(message = "SALE_PRICE_POSITIVE")
        Long salePrice,

        @Size(max = 100, message = "BARCODE_LENGTH")
        String barcode,

        @DecimalMin(value = "0.0", message = "LOW_STOCK_THRESHOLD_MIN")
        BigDecimal lowStockThreshold,

        Long branchId,

        Long version
) {
}
