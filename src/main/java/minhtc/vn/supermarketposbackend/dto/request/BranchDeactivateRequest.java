package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;

public record BranchDeactivateRequest(
        @NotBlank(message = "BRANCH_NAME_BLANK")
        String confirmBranchName
) {
}
