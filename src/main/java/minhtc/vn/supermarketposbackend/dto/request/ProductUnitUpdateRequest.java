package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ProductUnitUpdateRequest(
        @NotNull(message = "SALE_PRICE_NOTNULL")
        @Positive(message = "SALE_PRICE_POSITIVE")
        Long salePrice,

        @Size(max = 100, message = "BARCODE_LENGTH")
        String barcode,

        @NotNull(message = "CONVERSION_RATE_NOTNULL")
        @Min(value = 1, message = "CONVERSION_RATE_MIN")
        @Max(value = 10000, message = "CONVERSION_RATE_MAX")
        Integer conversionRate,

        Boolean isBaseUnit,

        Boolean isDefaultSale,

        Boolean isDefaultStockInUnit,

        Boolean active,

        Long version
) {
}
