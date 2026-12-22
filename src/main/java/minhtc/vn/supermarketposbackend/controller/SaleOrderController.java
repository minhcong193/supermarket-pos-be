package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.dto.request.ReasonRequest;
import minhtc.vn.supermarketposbackend.dto.request.SaleOrderCreateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.dto.response.SaleOrderResponse;
import minhtc.vn.supermarketposbackend.service.SaleOrderService;
import minhtc.vn.supermarketposbackend.util.OrderPricingEngine;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class SaleOrderController extends BaseController {

    private final SaleOrderService saleOrderService;

    @PostMapping("/preview")
    @PreAuthorize("hasAuthority('order.create')")
    public ResponseEntity<BaseResponse<OrderPricingEngine.OrderCalculation>> previewPricing(
            @Valid @RequestBody SaleOrderCreateRequest request) {
        return success(saleOrderService.previewPricing(request));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('order.create')")
    public ResponseEntity<BaseResponse<SaleOrderResponse>> createOrder(
            @Valid @RequestBody SaleOrderCreateRequest request) {
        return success(saleOrderService.createOrder(request));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('order.delete')")
    public ResponseEntity<BaseResponse<SaleOrderResponse>> cancelOrder(
            @PathVariable Long id,
            @Valid @RequestBody ReasonRequest request) {
        return success(saleOrderService.cancelOrder(id, request));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('order.view')")
    public ResponseEntity<BaseResponse<List<SaleOrderResponse>>> getAll() {
        return success(saleOrderService.findAllInScope());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('order.view')")
    public ResponseEntity<BaseResponse<SaleOrderResponse>> getById(@PathVariable Long id) {
        return success(saleOrderService.findById(id));
    }

    @GetMapping("/code/{code}")
    @PreAuthorize("hasAuthority('order.view')")
    public ResponseEntity<BaseResponse<SaleOrderResponse>> getByCode(@PathVariable String code) {
        return success(saleOrderService.findByCode(code));
    }
}
