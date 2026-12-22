package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotNull;
import minhtc.vn.supermarketposbackend.enums.BusinessType;

public record StoreOnboardingStep2Request(
        @NotNull(message = "BAD_REQUEST")
        BusinessType businessType
) {
}
