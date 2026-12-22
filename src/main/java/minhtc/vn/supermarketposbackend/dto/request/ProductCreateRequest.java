package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public record ProductCreateRequest(
        @NotBlank(message = "PRODUCT_NAME_BLANK")
        @Size(min = 3, max = 200, message = "PRODUCT_NAME_LENGTH")
        String name,

        @Size(max = 50, message = "PRODUCT_SKU_LENGTH")
        String sku,

        String description,

        Boolean allowFractionalSale,

        Boolean trackInventory,

        Long groupId,

        // HH-01: Đơn vị cơ bản, giá bán, mã vạch, giá vốn, tồn đầu kỳ theo chi nhánh
        Long unitId,

        @Positive(message = "SALE_PRICE_POSITIVE")
        Long salePrice,

        @Size(max = 100, message = "BARCODE_LENGTH")
        String barcode,

        @DecimalMin(value = "0.0", message = "AVERAGE_COST_MIN")
        BigDecimal costPrice,

        BigDecimal initialStock,

        @DecimalMin(value = "0.0", message = "LOW_STOCK_THRESHOLD_MIN")
        BigDecimal lowStockThreshold,

        Long branchId,

        // HH-03: Tối đa 5 đơn vị quy đổi kèm theo khi tạo sản phẩm
        @Valid
        List<ConversionUnitInput> conversionUnits
) {
    public record ConversionUnitInput(
            @NotNull(message = "UNIT_ID_NOTNULL")
            Long unitId,

            @NotNull(message = "CONVERSION_RATE_NOTNULL")
            @Min(value = 2, message = "CONVERSION_RATE_MIN")
            @Max(value = 10000, message = "CONVERSION_RATE_MAX")
            Integer conversionRate,

            @Positive(message = "SALE_PRICE_POSITIVE")
            Long salePrice,

            @Size(max = 100, message = "BARCODE_LENGTH")
            String barcode,

            Boolean isDefaultSale,

            Boolean isDefaultStockInUnit
    ) {
    }
}
