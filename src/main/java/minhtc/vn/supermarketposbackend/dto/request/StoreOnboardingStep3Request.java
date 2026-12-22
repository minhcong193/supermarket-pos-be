package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotNull;
import minhtc.vn.supermarketposbackend.enums.PaperSize;

public record StoreOnboardingStep3Request(
        @NotNull(message = "BAD_REQUEST")
        PaperSize paperSize,

        Boolean autoPrintAfterPayment
) {
}
