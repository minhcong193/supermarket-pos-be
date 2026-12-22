package minhtc.vn.supermarketposbackend.dto.response;

import java.time.LocalDateTime;

public record BranchResponse(
        Long id,
        String code,
        String name,
        String phone,
        String province,
        String ward,
        String addressDetail,
        String fullAddress,
        Boolean isDefault,
        Boolean active,
        Long version,
        Long warehouseId,
        String warehouseCode,
        String warehouseName,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
