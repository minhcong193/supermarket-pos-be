package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SupplierRequest(
        @Size(max = 30)
        String code,

        @NotBlank(message = "BAD_REQUEST")
        @Size(max = 200)
        String name,

        @Size(max = 20)
        String phone,

        @Size(max = 150)
        String email,

        @Size(max = 20)
        String taxCode,

        @Size(max = 500)
        String address,

        @Size(max = 150)
        String contactPerson,

        String note,

        Long version
) {
}