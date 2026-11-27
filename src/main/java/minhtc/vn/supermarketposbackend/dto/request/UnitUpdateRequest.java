package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UnitUpdateRequest(
        @NotBlank(message = "UNIT_NAME_BLANK")
        @Size(max = 100, message = "UNIT_NAME_LENGTH")
        String name,

        String description,

        Boolean active
) {
}
