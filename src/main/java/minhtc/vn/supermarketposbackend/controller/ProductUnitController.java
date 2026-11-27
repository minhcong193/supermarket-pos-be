package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.request.ProductUnitCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductUnitUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.entity.ProductUnit;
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
    public ResponseEntity<BaseResponse<ProductUnit>> create(
            @Valid @RequestBody ProductUnitCreateRequest request) {
        return success(productUnitService.create(request));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<List<ProductUnit>>> getAll() {
        return success(productUnitService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<ProductUnit>> getById(@PathVariable Long id) {
        return success(productUnitService.findById(id));
    }

    @GetMapping("/product/{productId}")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<List<ProductUnit>>> getByProductId(@PathVariable Long productId) {
        return success(productUnitService.findAllByProductId(productId));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('product.update')")
    public ResponseEntity<BaseResponse<ProductUnit>> update(
            @PathVariable Long id,
            @Valid @RequestBody ProductUnitUpdateRequest request) {
        return success(productUnitService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('product.delete')")
    public ResponseEntity<BaseResponse<ProductUnit>> delete(@PathVariable Long id) {
        return success(productUnitService.delete(id));
    }
}
