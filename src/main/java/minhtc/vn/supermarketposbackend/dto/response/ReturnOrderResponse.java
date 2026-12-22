package minhtc.vn.supermarketposbackend.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ReturnOrderResponse(
        Long id,
        String code,
        Long branchId,
        Long originalOrderId,
        String originalOrderCode,
        Long shiftId,
        Long exchangeOrderId,
        Long autoDisposalNoteId,
        Long itemsRefundTotal,
        Long roundingRefundAmount,
        Long totalRefund,
        String reason,
        String createdBy,
        LocalDateTime createdAt,
        List<ItemResponse> items
) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ItemResponse(
            Long id,
            Long originalOrderItemId,
            Long productId,
            Long productUnitId,
            String productName,
            String unitName,
            Integer conversionRate,
            BigDecimal quantity,
            BigDecimal baseQuantity,
            Long refundAmount,
            Long baseUnitCost,
            Boolean defective
    ) {
    }
}