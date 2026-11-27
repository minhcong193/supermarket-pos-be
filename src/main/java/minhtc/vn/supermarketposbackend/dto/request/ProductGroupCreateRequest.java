package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProductGroupCreateRequest(
        Long parentId,

        @NotBlank(message = "PRODUCT_GROUP_NAME_BLANK")
        @Size(max = 200, message = "PRODUCT_GROUP_NAME_LENGTH")
        String name,

        @NotBlank(message = "PRODUCT_GROUP_CODE_BLANK")
        @Size(max = 50, message = "PRODUCT_GROUP_CODE_LENGTH")
        String code,

        String description
) {
}
