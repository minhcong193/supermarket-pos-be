package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ActionRequest(
        @NotBlank(message = "ACTION_CODE_BLANK")
        @Size(max = 20, message = "ACTION_CODE_LENGTH")
        @Pattern(
                regexp = "view|create|update|delete|import|export",
                message = "ACTION_CODE_INVALID"
        )
        String code,

        @NotBlank(message = "ACTION_NAME_BLANK")
        @Size(max = 50, message = "ACTION_NAME_LENGTH")
        String name,

        @Size(max = 255, message = "ACTION_DESC_LENGTH")
        String description
) {
}
