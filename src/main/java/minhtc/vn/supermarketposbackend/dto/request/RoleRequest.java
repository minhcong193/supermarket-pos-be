package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RoleRequest(
        @NotBlank(message = "ROLE_NAME_BLANK")
        @Size(min = 2, max = 50, message = "ROLE_NAME_LENGTH")
        String name,

        @Size(max = 255, message = "ROLE_DESC_LENGTH")
        String description
) {
}
