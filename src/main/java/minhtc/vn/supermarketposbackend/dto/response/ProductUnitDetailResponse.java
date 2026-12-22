package minhtc.vn.supermarketposbackend.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record ProductUnitDetailResponse(
        Long id,
        Long productId,
        Long unitId,
        String unitCode,
        String unitName,
        Long salePrice,
        Long suggestedSalePrice,
        BigDecimal unitCost,
        String barcode,
        Integer conversionRate,
        Boolean isBaseUnit,
        Boolean isDefaultSale,
        Boolean isDefaultStockInUnit,
        Boolean active,
        boolean hasTransactions,
        Long version,
        List<String> warnings
) {
}
