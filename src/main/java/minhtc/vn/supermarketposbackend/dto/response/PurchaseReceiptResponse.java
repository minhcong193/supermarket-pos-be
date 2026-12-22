package minhtc.vn.supermarketposbackend.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import minhtc.vn.supermarketposbackend.enums.DiscountType;
import minhtc.vn.supermarketposbackend.enums.PurchaseReceiptStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PurchaseReceiptResponse(
        Long id,
        String code,
        Long branchId,
        Long supplierId,
        String supplierName,
        PurchaseReceiptStatus status,
        Long subtotal,
        DiscountType discountType,
        Long discountValue,
        Long discountAmount,
        Long totalAmount,
        String note,
        LocalDateTime completedAt,
        String completedBy,
        String cancelReason,
        LocalDateTime cancelledAt,
        String cancelledBy,
        String createdBy,
        Long version,
        List<ItemResponse> items
) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ItemResponse(
            Long id,
            Long productId,
            Long productUnitId,
            String productName,
            String unitName,
            Integer conversionRate,
            BigDecimal quantity,
            BigDecimal baseQuantity,
            Long unitPrice,
            Long lineGross,
            DiscountType discountType,
            Long discountValue,
            Long lineDiscountAmount,
            Long allocatedReceiptDiscount,
            Long lineNetAmount,
            BigDecimal effectiveBaseUnitCost
    ) {
    }
}