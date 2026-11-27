package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EmployeeRequest(
        @NotBlank(message = "EMPLOYEE_NAME_BLANK")
        @Size(min = 2, max = 100, message = "EMPLOYEE_NAME_LENGTH")
        String name,

        @NotBlank(message = "EMPLOYEE_USERNAME_BLANK")
        @Size(max = 50, message = "EMPLOYEE_USERNAME_LENGTH")
        String username,

        @NotNull(message = "EMPLOYEE_ROLE_ID_NOTNULL")
        Long roleId
) {
}
