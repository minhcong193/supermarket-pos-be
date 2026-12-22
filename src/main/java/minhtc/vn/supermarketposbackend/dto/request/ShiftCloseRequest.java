package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ShiftCloseRequest(
        @NotNull(message = "BAD_REQUEST")
        @Min(value = 0, message = "BAD_REQUEST")
        Long actualCash,

        String closeNote,

        Long version
) {
}