package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import minhtc.vn.supermarketposbackend.enums.DiscountType;

import java.math.BigDecimal;
import java.util.List;

public record PurchaseReceiptRequest(
        Long branchId,

        @NotNull(message = "NOT_EXISTS_SUPPLIER_ID")
        Long supplierId,

        @NotEmpty(message = "PURCHASE_ITEMS_REQUIRED")
        @Valid
        List<ItemRequest> items,

        DiscountType discountType,

        @Min(value = 0, message = "BAD_REQUEST")
        Long discountValue,

        String note,

        /** true -> hoàn tất phiếu ngay khi tạo */
        Boolean completeImmediately,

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
            BigDecimal quantity,

            @NotNull(message = "PURCHASE_UNIT_PRICE_INVALID")
            @Min(value = 0, message = "PURCHASE_UNIT_PRICE_INVALID")
            Long unitPrice,

            DiscountType discountType,

            @Min(value = 0, message = "BAD_REQUEST")
            Long discountValue
    ) {
    }
}