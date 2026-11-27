package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProductCreateRequest(
        @NotBlank(message = "PRODUCT_NAME_BLANK")
        @Size(min = 3, max = 200, message = "PRODUCT_NAME_LENGTH")
        String name,

        @Size(max = 50, message = "PRODUCT_SKU_LENGTH")
        String sku,

        String description,

        Boolean allowFractionalSale,

        Boolean trackInventory,

        Long groupId
) {
}
