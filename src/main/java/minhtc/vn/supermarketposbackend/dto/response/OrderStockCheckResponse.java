package minhtc.vn.supermarketposbackend.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record OrderStockCheckResponse(
        boolean valid,
        boolean allowNegativeStock,
        Long branchId,
        List<CheckedLine> lines,
        List<StockShortage> shortages
) {
    public record CheckedLine(
            Long productId,
            String productName,
            Long productUnitId,
            String unitName,
            BigDecimal quantity,
            Integer conversionRate,
            BigDecimal requiredBaseQuantity,
            Long salePrice,
            BigDecimal lineTotal,
            String invoiceLineLabel
    ) {
    }

    public record StockShortage(
            Long productId,
            String productName,
            BigDecimal availableBaseQuantity,
            BigDecimal requiredBaseQuantity,
            String baseUnitName,
            String message
    ) {
    }
}