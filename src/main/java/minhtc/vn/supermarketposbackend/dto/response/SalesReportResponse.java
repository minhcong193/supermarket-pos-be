package minhtc.vn.supermarketposbackend.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Báo cáo doanh thu, giá vốn hàng bán và lợi nhuận gộp.
 * Các trường giá vốn / lợi nhuận (costOfGoodsSold, grossProfit, grossMarginPercent)
 * bị bỏ hẳn khỏi JSON khi user không có quyền product_cost.view.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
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
        Long costOfGoodsSold,
        Long grossProfit,
        Double grossMarginPercent,
        long averageOrderValue,
        Map<String, Long> paymentMethodTotals,
        List<DailySummary> dailyBreakdown
) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record DailySummary(
            LocalDate date,
            long orderCount,
            long grossSales,
            long totalRefunds,
            long netRevenue,
            Long costOfGoodsSold,
            Long grossProfit,
            Double grossMarginPercent
    ) {
    }
}