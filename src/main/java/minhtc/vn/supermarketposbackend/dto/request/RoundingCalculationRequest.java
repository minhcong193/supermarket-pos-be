package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotNull;

public record RoundingCalculationRequest(
        @NotNull(message = "BAD_REQUEST")
        Long orderTotal
) {
}
