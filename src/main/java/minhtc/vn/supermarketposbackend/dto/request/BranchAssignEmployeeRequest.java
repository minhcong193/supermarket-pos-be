package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.NotNull;

public record BranchAssignEmployeeRequest(
        @NotNull(message = "NOT_EXISTS_EMPLOYEE_ID")
        Long employeeId,

        Boolean isPrimary
) {
}
