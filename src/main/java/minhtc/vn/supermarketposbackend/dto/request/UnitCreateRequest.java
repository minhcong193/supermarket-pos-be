package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UnitCreateRequest(
        @NotBlank(message = "UNIT_NAME_BLANK")
        @Size(max = 100, message = "UNIT_NAME_LENGTH")
        String name,

        @NotBlank(message = "UNIT_CODE_BLANK")
        @Size(max = 30, message = "UNIT_CODE_LENGTH")
        String code,

        String description
) {
}
