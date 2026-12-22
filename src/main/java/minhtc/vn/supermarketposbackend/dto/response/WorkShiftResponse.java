package minhtc.vn.supermarketposbackend.dto.response;

import minhtc.vn.supermarketposbackend.enums.WorkShiftStatus;

import java.time.LocalDateTime;

public record WorkShiftResponse(
        Long id,
        Long branchId,
        String branchCode,
        String branchName,
        Long employeeId,
        String openedBy,
        String closedBy,
        WorkShiftStatus status,
        Long openingCash,
        Long cashSalesNet,
        Long cashRefunds,
        Long expectedCash,
        Long actualCash,
        Long cashDifference,
        String closeNote,
        LocalDateTime openedAt,
        LocalDateTime closedAt,
        boolean over24Hours,
        Long version
) {
}