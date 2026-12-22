package minhtc.vn.supermarketposbackend.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import minhtc.vn.supermarketposbackend.enums.MovementReferenceType;
import minhtc.vn.supermarketposbackend.enums.MovementType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record StockCardEntryResponse(
        Long id,
        Long productId,
        Long branchId,
        MovementType movementType,
        MovementReferenceType referenceType,
        String referenceId,
        BigDecimal unitQuantity,
        Integer conversionRate,
        BigDecimal baseQuantity,
        BigDecimal baseUnitCost,
        BigDecimal balanceAfter,
        String note,
        String createdBy,
        LocalDateTime createdAt
) {
}