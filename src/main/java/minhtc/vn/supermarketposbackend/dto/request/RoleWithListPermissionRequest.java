package minhtc.vn.supermarketposbackend.dto.request;

import java.util.List;

public record RoleWithListPermissionRequest(
        Long roleId,
        List<FunctionActionsRequest> permissions
) {
}
