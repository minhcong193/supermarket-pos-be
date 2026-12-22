package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.dto.request.ExchangeOrderRequest;
import minhtc.vn.supermarketposbackend.dto.request.ReturnOrderCreateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.dto.response.ExchangeOrderResponse;
import minhtc.vn.supermarketposbackend.dto.response.ReturnOrderResponse;
import minhtc.vn.supermarketposbackend.service.ReturnOrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/returns")
@RequiredArgsConstructor
public class ReturnOrderController extends BaseController {

    private final ReturnOrderService returnOrderService;

    @PostMapping
    @PreAuthorize("hasAuthority('return.create')")
    public ResponseEntity<BaseResponse<ReturnOrderResponse>> createReturn(
            @Valid @RequestBody ReturnOrderCreateRequest request) {
        return success(returnOrderService.createReturn(request));
    }

    @PostMapping("/exchange")
    @PreAuthorize("hasAuthority('return.create') and hasAuthority('order.create')")
    public ResponseEntity<BaseResponse<ExchangeOrderResponse>> exchange(
            @Valid @RequestBody ExchangeOrderRequest request) {
        return success(returnOrderService.exchange(request));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('return.view')")
    public ResponseEntity<BaseResponse<List<ReturnOrderResponse>>> getAll() {
        return success(returnOrderService.findAllInScope());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('return.view')")
    public ResponseEntity<BaseResponse<ReturnOrderResponse>> getById(@PathVariable Long id) {
        return success(returnOrderService.findById(id));
    }

    @GetMapping("/order/{originalOrderId}")
    @PreAuthorize("hasAuthority('return.view')")
    public ResponseEntity<BaseResponse<List<ReturnOrderResponse>>> getByOriginalOrder(
            @PathVariable Long originalOrderId) {
        return success(returnOrderService.findByOriginalOrderId(originalOrderId));
    }
}
