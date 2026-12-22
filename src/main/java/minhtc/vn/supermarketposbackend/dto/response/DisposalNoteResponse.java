package minhtc.vn.supermarketposbackend.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import minhtc.vn.supermarketposbackend.enums.DisposalNoteStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record DisposalNoteResponse(
        Long id,
        String code,
        Long branchId,
        DisposalNoteStatus status,
        String reason,
        Long sourceReturnId,
        String createdBy,
        String approvedBy,
        LocalDateTime approvedAt,
        String rejectedBy,
        LocalDateTime rejectedAt,
        String rejectReason,
        Long version,
        List<ItemResponse> items
) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ItemResponse(
            Long id,
            Long productId,
            Long productUnitId,
            String productName,
            String unitName,
            Integer conversionRate,
            BigDecimal quantity,
            BigDecimal baseQuantity,
            Long unitCostAtApproval
    ) {
    }
}