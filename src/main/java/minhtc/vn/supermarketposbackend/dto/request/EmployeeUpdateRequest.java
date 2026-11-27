package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EmployeeUpdateRequest(
        @NotBlank(message = "EMPLOYEE_NAME_BLANK")
        @Size(min = 2, max = 100, message = "EMPLOYEE_NAME_LENGTH")
        String name,

        @NotNull(message = "EMPLOYEE_ROLE_ID_NOTNULL")
        Long roleId,

        @NotBlank(message = "EMPLOYEE_STATUS_BLANK")
        @Pattern(
                regexp = "invited|active|locked|offboarded",
                message = "EMPLOYEE_STATUS_INVALID"
        )
        String status
) {
}
