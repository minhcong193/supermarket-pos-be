package minhtc.vn.supermarketposbackend.dto.response;

import java.util.List;

public record RoleWithPermissionsResponse(
        List<Long> rolePermissionIds,
        String role,

        List<String> functionActions


) {
}
