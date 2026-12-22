package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.response.*;

import java.time.LocalDate;
import java.util.List;

public interface ReportAndStockQueryService {

    List<StockAvailabilityResponse> getStockAvailability(Long branchId);

    List<StockCardEntryResponse> getStockLedger(Long productId, Long branchId);

    DashboardResponse getDailyDashboard(Long branchId);

    SalesReportResponse getSalesReport(Long branchId, LocalDate fromDate, LocalDate toDate);

    List<TopProductReportResponse> getTopSellingProducts(Long branchId, LocalDate fromDate, LocalDate toDate, int limit);

    StockReportResponse getStockReport(Long branchId, LocalDate fromDate, LocalDate toDate);
}