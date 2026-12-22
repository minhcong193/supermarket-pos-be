package minhtc.vn.supermarketposbackend.dto.response;

import java.time.LocalDate;
import java.util.List;

public record DashboardResponse(
        LocalDate date,
        long completedOrderCount,
        long cancelledOrderCount,
        long returnOrderCount,
        long grossSales,
        long totalRefunds,
        long netRevenue,
        long lowStockProductCount,
        long outOfStockProductCount,
        List<WorkShiftResponse> over24HourOpenShifts
) {
}