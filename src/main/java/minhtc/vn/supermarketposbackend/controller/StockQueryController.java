package minhtc.vn.supermarketposbackend.controller;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.dto.response.StockAvailabilityResponse;
import minhtc.vn.supermarketposbackend.dto.response.StockCardEntryResponse;
import minhtc.vn.supermarketposbackend.service.ReportAndStockQueryService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/stock")
@RequiredArgsConstructor
public class StockQueryController extends BaseController {

    private final ReportAndStockQueryService reportAndStockQueryService;

    @GetMapping("/availability")
    @PreAuthorize("hasAuthority('stock.view')")
    public ResponseEntity<BaseResponse<List<StockAvailabilityResponse>>> getAvailability(
            @RequestParam(required = false) Long branchId) {
        return success(reportAndStockQueryService.getStockAvailability(branchId));
    }

    @GetMapping("/ledger")
    @PreAuthorize("hasAuthority('stock.view')")
    public ResponseEntity<BaseResponse<List<StockCardEntryResponse>>> getLedger(
            @RequestParam Long productId,
            @RequestParam(required = false) Long branchId) {
        return success(reportAndStockQueryService.getStockLedger(productId, branchId));
    }
}