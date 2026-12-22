package minhtc.vn.supermarketposbackend.controller;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.dto.response.*;
import minhtc.vn.supermarketposbackend.service.ReportAndStockQueryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController extends BaseController {

    private final ReportAndStockQueryService reportAndStockQueryService;

    @GetMapping("/dashboard")
    @PreAuthorize("hasAuthority('dashboard.view')")
    public ResponseEntity<BaseResponse<DashboardResponse>> getDashboard(
            @RequestParam(required = false) Long branchId) {
        return success(reportAndStockQueryService.getDailyDashboard(branchId));
    }

    @GetMapping("/sales")
    @PreAuthorize("hasAuthority('report_sales.view')")
    public ResponseEntity<BaseResponse<SalesReportResponse>> getSalesReport(
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now();
        LocalDate start = from != null ? from : end.minusDays(6);
        return success(reportAndStockQueryService.getSalesReport(branchId, start, end));
    }

    @GetMapping("/top-products")
    @PreAuthorize("hasAuthority('report_sales.view')")
    public ResponseEntity<BaseResponse<List<TopProductReportResponse>>> getTopProducts(
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "10") int limit) {
        LocalDate end = to != null ? to : LocalDate.now();
        LocalDate start = from != null ? from : end.minusDays(6);
        return success(reportAndStockQueryService.getTopSellingProducts(branchId, start, end, limit));
    }

    @GetMapping("/stock")
    @PreAuthorize("hasAuthority('report_stock.view')")
    public ResponseEntity<BaseResponse<StockReportResponse>> getStockReport(
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now();
        LocalDate start = from != null ? from : end.minusDays(6);
        return success(reportAndStockQueryService.getStockReport(branchId, start, end));
    }
}