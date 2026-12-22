package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProductGroupUpdateRequest(
        Long parentId,

        @NotBlank(message = "PRODUCT_GROUP_NAME_BLANK")
        @Size(max = 200, message = "PRODUCT_GROUP_NAME_LENGTH")
        String name,

        String description,

        Boolean active,

        Long version
) {
}
