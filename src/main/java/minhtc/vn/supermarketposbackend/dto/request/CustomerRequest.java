package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CustomerRequest(
        @Size(max = 30)
        String code,

        @NotBlank(message = "BAD_REQUEST")
        @Size(max = 200)
        String name,

        @Size(max = 20)
        String phone,

        @Size(max = 150)
        String email,

        @Size(max = 500)
        String address,

        String note,

        Long version
) {
}