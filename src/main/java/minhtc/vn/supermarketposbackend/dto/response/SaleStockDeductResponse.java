package minhtc.vn.supermarketposbackend.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record SaleStockDeductResponse(
        String orderCode,
        Long branchId,
        List<DeductedLine> items
) {
    public record DeductedLine(
            Long productId,
            String productName,
            Long productUnitId,
            String unitName,
            BigDecimal quantity,
            Integer conversionRate,
            BigDecimal deductedBaseQuantity,
            Long salePrice,
            String invoiceLineLabel,
            BigDecimal remainingBaseQuantity,
            String formattedRemainingStock
    ) {
    }
}