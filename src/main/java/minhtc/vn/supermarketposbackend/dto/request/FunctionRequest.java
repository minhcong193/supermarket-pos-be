package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record FunctionRequest(
        @NotBlank(message = "FUNCTION_CODE_BLANK")
        @Size(max = 50, message = "FUNCTION_CODE_LENGTH")
        @Pattern(
                regexp = "^[a-z][a-z0-9_]*$",
                message = "FUNCTION_CODE_INVALID"
        )
        String code,

        @NotBlank(message = "FUNCTION_NAME_BLANK")
        @Size(max = 100, message = "FUNCTION_NAME_LENGTH")
        String name,

        @Size(max = 255, message = "FUNCTION_DESC_LENGTH")
        String description
) {
}
