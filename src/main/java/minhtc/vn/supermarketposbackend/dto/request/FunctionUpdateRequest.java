package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record FunctionUpdateRequest(
        @Size(max = 100, message = "FUNCTION_NAME_LENGTH")
        String name,

        @Size(max = 255, message = "FUNCTION_DESC_LENGTH")
        String description,

        Boolean active
) {
}
