package minhtc.vn.supermarketposbackend.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record SalesReportResponse(
        LocalDate fromDate,
        LocalDate toDate,
        long completedOrderCount,
        long cancelledOrderCount,
        long returnOrderCount,
        long subtotal,
        long totalOrderDiscounts,
        long totalTax,
        long totalRounding,
        long grossSales,
        long totalRefunds,
        long netRevenue,
        Map<String, Long> paymentMethodTotals,
        List<DailySummary> dailyBreakdown
) {
    public record DailySummary(
            LocalDate date,
            long orderCount,
            long grossSales,
            long totalRefunds,
            long netRevenue
    ) {
    }
}