package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ShiftOpenRequest(
        Long branchId,

        @NotNull(message = "BAD_REQUEST")
        @Min(value = 0, message = "BAD_REQUEST")
        Long openingCash
) {
}