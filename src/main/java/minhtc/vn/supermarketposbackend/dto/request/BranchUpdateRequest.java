package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BranchUpdateRequest(
        @NotBlank(message = "BRANCH_NAME_BLANK")
        @Size(max = 200, message = "BRANCH_NAME_LENGTH")
        String name,

        @Size(max = 20)
        String phone,

        @Size(max = 100)
        String province,

        @Size(max = 100)
        String ward,

        @Size(max = 255)
        String addressDetail,

        Boolean isDefault,

        Long version
) {
}
