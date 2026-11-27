package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotNull;

public record RolePermissionRequest(
        @NotNull(message = "ROLE_ID_NOTNULL")
        Long roleId,

        @NotNull(message = "FUNCTION_ID_NOTNULL")
        Long functionId,

        @NotNull(message = "ACTION_ID_NOTNULL")
        Long actionId
) {
}
