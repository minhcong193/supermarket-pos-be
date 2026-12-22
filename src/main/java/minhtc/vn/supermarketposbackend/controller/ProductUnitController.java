package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.request.ProductUnitCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductUnitUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.entity.ProductUnit;
import minhtc.vn.supermarketposbackend.dto.response.ProductUnitDetailResponse;
import minhtc.vn.supermarketposbackend.dto.response.SuggestedPriceResponse;
import minhtc.vn.supermarketposbackend.service.ProductUnitService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/product-units")
@RequiredArgsConstructor
@Slf4j
public class ProductUnitController extends BaseController {

    private final ProductUnitService productUnitService;

    @PostMapping
    @PreAuthorize("hasAuthority('product.create')")
    public ResponseEntity<BaseResponse<ProductUnitDetailResponse>> create(
            @Valid @RequestBody ProductUnitCreateRequest request) {
        return success(productUnitService.create(request));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<List<ProductUnitDetailResponse>>> getAll() {
        return success(productUnitService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<ProductUnitDetailResponse>> getById(@PathVariable Long id) {
        return success(productUnitService.findById(id));
    }

    @GetMapping("/product/{productId}")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<List<ProductUnitDetailResponse>>> getByProductId(
            @PathVariable Long productId,
            @RequestParam(defaultValue = "false") boolean includeInactive) {
        return success(productUnitService.findAllByProductId(productId, includeInactive));
    }

    /**
     * HH-03: Tính giá gợi ý = giá đơn vị cơ bản × tỷ lệ quy đổi.
     */
    @GetMapping("/suggest-price")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<SuggestedPriceResponse>> suggestPrice(
            @RequestParam Long productId,
            @RequestParam Integer conversionRate) {
        return success(productUnitService.suggestSalePrice(productId, conversionRate));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('product.update')")
    public ResponseEntity<BaseResponse<ProductUnitDetailResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody ProductUnitUpdateRequest request) {
        return success(productUnitService.update(id, request));
    }

    /**
     * HH-03: Ngừng dùng đơn vị quy đổi (giữ lịch sử giao dịch để tạo đơn vị mới).
     */
    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('product.update')")
    public ResponseEntity<BaseResponse<ProductUnitDetailResponse>> deactivate(@PathVariable Long id) {
        return success(productUnitService.deactivate(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('product.delete')")
    public ResponseEntity<BaseResponse<ProductUnitDetailResponse>> delete(@PathVariable Long id) {
        return success(productUnitService.delete(id));
    }
}
