package minhtc.vn.supermarketposbackend.dto.response;

import java.util.List;

public record BranchDeactivateCheckResponse(
        Long branchId,
        String branchCode,
        String branchName,
        boolean canDeactivate,
        List<DeactivateCondition> conditions
) {
    public record DeactivateCondition(
            String key,
            String label,
            boolean passed,
            long blockingCount,
            String detail,
            String actionLink
    ) {
    }
}
