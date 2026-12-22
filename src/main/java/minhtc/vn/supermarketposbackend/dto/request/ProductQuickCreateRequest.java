package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/**
 * HH-01: Thêm nhanh sản phẩm khi quét mã vạch chưa có ở POS hoặc phiếu nhập.
 * Chỉ bắt buộc: tên, giá bán, đơn vị.
 */
public record ProductQuickCreateRequest(
        @NotBlank(message = "PRODUCT_NAME_BLANK")
        @Size(min = 3, max = 200, message = "PRODUCT_NAME_LENGTH")
        String name,

        @NotNull(message = "SALE_PRICE_NOTNULL")
        @Positive(message = "SALE_PRICE_POSITIVE")
        Long salePrice,

        @NotNull(message = "UNIT_ID_NOTNULL")
        Long unitId,

        @Size(max = 100, message = "BARCODE_LENGTH")
        String barcode,

        @Size(max = 50, message = "PRODUCT_SKU_LENGTH")
        String sku,

        Long groupId,

        @DecimalMin(value = "0.0", message = "AVERAGE_COST_MIN")
        BigDecimal costPrice,

        BigDecimal initialStock,

        Long branchId,

        Boolean allowFractionalSale,

        Boolean trackInventory
) {
}
