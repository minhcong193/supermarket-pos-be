package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StoreOnboardingStep1Request(
        @NotBlank(message = "STORE_NAME_BLANK")
        @Size(max = 200, message = "STORE_NAME_LENGTH")
        String name,

        @Size(max = 20)
        String phone,

        @Size(max = 100)
        String province,

        @Size(max = 100)
        String ward,

        @Size(max = 255)
        String addressDetail,

        @Size(max = 20)
        String taxCode
) {
}
