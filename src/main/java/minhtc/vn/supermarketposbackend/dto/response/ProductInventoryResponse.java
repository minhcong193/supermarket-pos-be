package minhtc.vn.supermarketposbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductInventoryResponse(
        Long id,
        Long productId,
        Long branchId,
        String branchCode,
        String branchName,
        BigDecimal quantityOnHand,
        String formattedStock,
        BigDecimal lowStockThreshold,
        BigDecimal averageCost,
        Long version,
        LocalDateTime updatedAt
) {
}
