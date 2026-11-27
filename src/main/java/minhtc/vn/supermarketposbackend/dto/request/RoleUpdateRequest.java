package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RoleUpdateRequest(
        @Size(max = 255, message = "ROLE_DESC_LENGTH")
        String description,

        Boolean active
) {
}
