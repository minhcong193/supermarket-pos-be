package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ActionUpdateRequest(
        @NotBlank(message = "ACTION_NAME_BLANK")
        @Size(max = 50, message = "ACTION_NAME_LENGTH")
        String name,

        @Size(max = 255, message = "ACTION_DESC_LENGTH")
        String description
) {
}
