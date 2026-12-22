package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.request.ProductCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductQuickCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BarcodeScanResponse;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.dto.response.ProductDeleteResponse;
import minhtc.vn.supermarketposbackend.dto.response.ProductDetailResponse;
import minhtc.vn.supermarketposbackend.entity.Product;
import minhtc.vn.supermarketposbackend.enums.StockStatusFilter;
import minhtc.vn.supermarketposbackend.service.ProductService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
@Slf4j
public class ProductController extends BaseController {

    private final ProductService productService;

    @PostMapping
    @PreAuthorize("hasAuthority('product.create')")
    public ResponseEntity<BaseResponse<ProductDetailResponse>> create(
            @Valid @RequestBody ProductCreateRequest request) {
        return success(productService.create(request));
    }

    /**
     * HH-01: Thêm nhanh sản phẩm khi quét mã vạch chưa có tại POS / phiếu nhập.
     */
    @PostMapping("/quick")
    @PreAuthorize("hasAuthority('product.create')")
    public ResponseEntity<BaseResponse<ProductDetailResponse>> quickCreate(
            @Valid @RequestBody ProductQuickCreateRequest request) {
        return success(productService.quickCreate(request));
    }

    @PostMapping(value = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('product.update')")
    public ResponseEntity<BaseResponse<Product>> uploadImage(
            @PathVariable Long id,
            @RequestParam MultipartFile image) throws IOException {
        return success(productService.uploadImage(id, image));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<List<ProductDetailResponse>>> getAll(
            @RequestParam(required = false) Long branchId,
            @RequestParam(defaultValue = "false") boolean includeInactive) {
        return success(productService.findAll(branchId, includeInactive));
    }

    /**
     * HH-01: Tìm theo tên không dấu ("hao hao" -> "Hảo Hảo"), SKU, mã vạch;
     * lọc theo nhóm hàng, mức tồn (IN_STOCK, LOW_STOCK, OUT_OF_STOCK, NEGATIVE_STOCK).
     */
    @GetMapping("/search")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<Page<ProductDetailResponse>>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long groupId,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) StockStatusFilter stockStatus,
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @PageableDefault(size = 20) Pageable pageable) {
        return success(productService.search(keyword, groupId, branchId, stockStatus, includeInactive, pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<ProductDetailResponse>> getById(
            @PathVariable Long id,
            @RequestParam(required = false) Long branchId) {
        return success(productService.findById(id, branchId));
    }

    @GetMapping("/barcode/{barcode}")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<BarcodeScanResponse>> findByBarcode(
            @PathVariable String barcode,
            @RequestParam(required = false) Long branchId,
            @RequestParam(defaultValue = "false") boolean includeInactive) {
        return success(productService.findByBarcode(barcode, branchId, includeInactive));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('product.update')")
    public ResponseEntity<BaseResponse<ProductDetailResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody ProductUpdateRequest request) {
        return success(productService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('product.delete')")
    public ResponseEntity<BaseResponse<ProductDeleteResponse>> delete(@PathVariable Long id) {
        return success(productService.delete(id));
    }

    @PostMapping("/{id}/discontinue")
    @PreAuthorize("hasAuthority('product.delete')")
    public ResponseEntity<BaseResponse<ProductDetailResponse>> discontinue(@PathVariable Long id) {
        return success(productService.discontinue(id));
    }

    @PostMapping("/{id}/reactivate")
    @PreAuthorize("hasAuthority('product.update')")
    public ResponseEntity<BaseResponse<ProductDetailResponse>> reactivate(@PathVariable Long id) {
        return success(productService.reactivate(id));
    }
}
