package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.request.ProductInventoryCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductInventoryUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.dto.request.*;
import minhtc.vn.supermarketposbackend.dto.response.*;
import minhtc.vn.supermarketposbackend.entity.ProductInventory;
import minhtc.vn.supermarketposbackend.service.ProductInventoryService;
import minhtc.vn.supermarketposbackend.service.ProductUnitConversionService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/product-inventories")
@RequiredArgsConstructor
@Slf4j
public class ProductInventoryController extends BaseController {

    private final ProductInventoryService productInventoryService;
    private final ProductUnitConversionService productUnitConversionService;

    @PostMapping
    @PreAuthorize("hasAuthority('product.create')")
    public ResponseEntity<BaseResponse<ProductInventoryResponse>> create(
            @Valid @RequestBody ProductInventoryCreateRequest request) {
        return success(productInventoryService.create(request));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<List<ProductInventoryResponse>>> getAll() {
        return success(productInventoryService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<ProductInventoryResponse>> getById(@PathVariable Long id) {
        return success(productInventoryService.findById(id));
    }

    @GetMapping("/product/{productId}")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<ProductInventoryResponse>> getByProductId(
            @PathVariable Long productId,
            @RequestParam(required = false) Long branchId) {
        return success(productInventoryService.findByProductId(productId, branchId));
    }

//    @PutMapping("/{id}")
//    @PreAuthorize("hasAuthority('product.update')")
//    public ResponseEntity<BaseResponse<ProductInventory>> update(
//            @PathVariable Long id,
//            @Valid @RequestBody ProductInventoryUpdateRequest request) {
//        return success(productInventoryService.update(id, request));
//    }
    /**
     * HH-01: Xem tồn kho của sản phẩm trên tất cả các chi nhánh đang hoạt động (VD: CN01 tồn 48, CN02 tồn 0).
     */
    @GetMapping("/product/{productId}/branches")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<List<ProductInventoryResponse>>> getByProductAcrossBranches(
            @PathVariable Long productId) {
        return success(productInventoryService.findAllByProductIdAcrossBranches(productId));
    }

    /**
     * HT-04: Xem danh sách tồn kho tại 1 chi nhánh (hỗ trợ lọc hasStock=true khi kiểm tra ngừng chi nhánh).
     */
    @GetMapping("/branch/{branchId}")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<List<ProductInventoryResponse>>> getByBranchId(
            @PathVariable Long branchId,
            @RequestParam(defaultValue = "false") boolean hasStock) {
        return success(productInventoryService.findAllByBranchId(branchId, hasStock));
    }

    /**
     * HH-01: Chỉ Admin được sửa tay giá vốn, bắt buộc có lý do, ghi nhật ký (HT-03).
     */
    @PutMapping("/cost")
    @PreAuthorize("hasAuthority('product_cost.update')")
    public ResponseEntity<BaseResponse<ProductInventoryResponse>> updateCostPrice(
            @Valid @RequestBody ProductCostUpdateRequest request) {
        ProductInventory inv = productInventoryService.getOrCreateEntity(request.productId(), request.branchId());
        return success(productInventoryService.updateAverageCost(inv.getId(), request));
    }

    /**
     * HH-03: Kiểm tra tồn cộng dồn mọi dòng cùng sản phẩm trong đơn hàng.
     */
    @PostMapping("/check-order-stock")
    @PreAuthorize("hasAuthority('order.create') or hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<OrderStockCheckResponse>> checkOrderStock(
            @Valid @RequestBody OrderStockCheckRequest request) {
        return success(productUnitConversionService.checkOrderStock(request));
    }

    /**
     * HH-03: Chốt đơn bán hàng -> trừ tồn quy đổi theo đơn vị cơ bản (quantity × conversionRate).
     */
    @PostMapping("/sale-deduct")
    @PreAuthorize("hasAuthority('order.create')")
    public ResponseEntity<BaseResponse<SaleStockDeductResponse>> deductStockForSale(
            @Valid @RequestBody SaleStockDeductRequest request) {
        return success(productUnitConversionService.deductStockForSale(request));
    }

    /**
     * HH-03 & HH-01: Nhập hàng theo đơn vị quy đổi -> cộng tồn theo đơn vị cơ bản & tính lại giá vốn bình quân.
     */
    @PostMapping("/purchase-receive")
    @PreAuthorize("hasAuthority('purchase.create')")
    public ResponseEntity<BaseResponse<PurchaseStockReceiveResponse>> receiveStockForPurchase(
            @Valid @RequestBody PurchaseStockReceiveRequest request) {
        return success(productUnitConversionService.receiveStockForPurchase(request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('product.delete')")
    public ResponseEntity<BaseResponse<ProductInventory>> delete(@PathVariable Long id) {
        return success(productInventoryService.delete(id));
    }
}
