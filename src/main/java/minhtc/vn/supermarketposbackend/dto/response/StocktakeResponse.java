package minhtc.vn.supermarketposbackend.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import minhtc.vn.supermarketposbackend.enums.StocktakeStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record StocktakeResponse(
        Long id,
        String code,
        Long branchId,
        StocktakeStatus status,
        String note,
        String createdBy,
        String approvedBy,
        LocalDateTime approvedAt,
        String cancelledBy,
        LocalDateTime cancelledAt,
        Long version,
        List<ItemResponse> items
) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ItemResponse(
            Long id,
            Long productId,
            String productName,
            BigDecimal countedBaseQuantity,
            BigDecimal systemBaseQuantity,
            BigDecimal varianceBaseQuantity,
            Long unitCostAtApproval
    ) {
    }
}