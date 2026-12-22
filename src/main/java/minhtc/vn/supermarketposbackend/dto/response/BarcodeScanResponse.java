package minhtc.vn.supermarketposbackend.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record BarcodeScanResponse(
        Long productId,
        String productName,
        String sku,
        String imageUrl,
        Boolean allowFractionalSale,
        Boolean trackInventory,
        Boolean active,
        ProductUnitDetailResponse matchedUnit,
        List<ProductUnitDetailResponse> availableUnits,
        Long branchId,
        BigDecimal quantityOnHand,
        String formattedStock,
        String defaultLineDisplay,
        boolean allowNegativeStock
) {
}
