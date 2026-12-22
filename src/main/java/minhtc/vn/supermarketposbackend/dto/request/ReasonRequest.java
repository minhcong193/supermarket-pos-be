package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;

public record ReasonRequest(
        @NotBlank(message = "REASON_REQUIRED")
        String reason
) {
}