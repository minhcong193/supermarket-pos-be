package minhtc.vn.supermarketposbackend.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record PurchaseStockReceiveResponse(
        String receiptCode,
        Long branchId,
        List<ReceivedLine> items
) {
    public record ReceivedLine(
            Long productId,
            String productName,
            Long productUnitId,
            String unitName,
            BigDecimal quantity,
            Integer conversionRate,
            BigDecimal addedBaseQuantity,
            BigDecimal purchaseUnitPrice,
            BigDecimal calculatedBaseUnitCost,
            BigDecimal newAverageCost,
            BigDecimal newBalanceBaseQuantity,
            String formattedNewStock
    ) {
    }
}