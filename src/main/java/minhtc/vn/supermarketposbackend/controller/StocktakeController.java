package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.dto.request.StocktakeRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.dto.response.StocktakeResponse;
import minhtc.vn.supermarketposbackend.service.StocktakeService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/stocktakes")
@RequiredArgsConstructor
public class StocktakeController extends BaseController {

    private final StocktakeService stocktakeService;

    @PostMapping
    @PreAuthorize("hasAuthority('stocktake.create')")
    public ResponseEntity<BaseResponse<StocktakeResponse>> create(
            @Valid @RequestBody StocktakeRequest request) {
        return success(stocktakeService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('stocktake.update')")
    public ResponseEntity<BaseResponse<StocktakeResponse>> updateCounting(
            @PathVariable Long id,
            @Valid @RequestBody StocktakeRequest request) {
        return success(stocktakeService.updateCounting(id, request));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAuthority('stocktake_approval.update')")
    public ResponseEntity<BaseResponse<StocktakeResponse>> approve(@PathVariable Long id) {
        return success(stocktakeService.approve(id));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('stocktake.update')")
    public ResponseEntity<BaseResponse<StocktakeResponse>> cancel(@PathVariable Long id) {
        return success(stocktakeService.cancel(id));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('stocktake.view')")
    public ResponseEntity<BaseResponse<List<StocktakeResponse>>> getAll() {
        return success(stocktakeService.findAllInScope());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('stocktake.view')")
    public ResponseEntity<BaseResponse<StocktakeResponse>> getById(@PathVariable Long id) {
        return success(stocktakeService.findById(id));
    }
}