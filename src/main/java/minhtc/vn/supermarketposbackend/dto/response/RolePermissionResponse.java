package minhtc.vn.supermarketposbackend.dto.response;

import jakarta.validation.constraints.NotNull;

public record RolePermissionResponse(

        Long rolePermissionId,
        String role,

        String function,

        String action
) {
}
