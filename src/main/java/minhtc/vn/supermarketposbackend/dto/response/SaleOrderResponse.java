package minhtc.vn.supermarketposbackend.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import minhtc.vn.supermarketposbackend.enums.DiscountType;
import minhtc.vn.supermarketposbackend.enums.PaymentMethod;
import minhtc.vn.supermarketposbackend.enums.SaleOrderStatus;
import minhtc.vn.supermarketposbackend.enums.VatMode;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SaleOrderResponse(
        Long id,
        String code,
        Long branchId,
        Long shiftId,
        Long customerId,
        SaleOrderStatus status,
        Long subtotal,
        DiscountType orderDiscountType,
        Long orderDiscountValue,
        Long orderDiscountAmount,
        VatMode vatMode,
        Long totalTax,
        Long totalBeforeRounding,
        Integer roundingUnit,
        Long roundingAmount,
        String roundingLabel,
        Long totalPayable,
        Long totalPaid,
        Long changeAmount,
        Long cashNetReceived,
        Long totalRefunded,
        String storeConfigSnapshot,
        Boolean soldOffline,
        LocalDateTime soldAt,
        String cancelReason,
        LocalDateTime cancelledAt,
        String cancelledBy,
        String note,
        String createdBy,
        Long version,
        List<ItemResponse> items,
        List<PaymentResponse> payments
) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ItemResponse(
            Long id,
            Long productId,
            Long productUnitId,
            String productName,
            String productSku,
            String unitName,
            Integer conversionRate,
            BigDecimal quantity,
            BigDecimal baseQuantity,
            BigDecimal returnedQuantity,
            Long refundedAmount,
            Long unitPrice,
            Boolean priceOverridden,
            Long lineGross,
            DiscountType discountType,
            Long discountValue,
            Long lineDiscountAmount,
            Long lineNetBeforeOrderDiscount,
            Long allocatedOrderDiscount,
            Long lineAfterAllocation,
            Integer taxRate,
            Long taxAmount,
            Long lineRefundableTotal,
            Long baseUnitCost,
            String invoiceLineLabel
    ) {
    }

    public record PaymentResponse(
            Long id,
            PaymentMethod method,
            Long amount,
            String reference
    ) {
    }
}