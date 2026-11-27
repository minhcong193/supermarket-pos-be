package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.request.ProductInventoryCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductInventoryUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.entity.ProductInventory;
import minhtc.vn.supermarketposbackend.service.ProductInventoryService;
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

    @PostMapping
    @PreAuthorize("hasAuthority('product.create')")
    public ResponseEntity<BaseResponse<ProductInventory>> create(
            @Valid @RequestBody ProductInventoryCreateRequest request) {
        return success(productInventoryService.create(request));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<List<ProductInventory>>> getAll() {
        return success(productInventoryService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<ProductInventory>> getById(@PathVariable Long id) {
        return success(productInventoryService.findById(id));
    }

    @GetMapping("/product/{productId}")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<ProductInventory>> getByProductId(@PathVariable Long productId) {
        return success(productInventoryService.findByProductId(productId));
    }

//    @PutMapping("/{id}")
//    @PreAuthorize("hasAuthority('product.update')")
//    public ResponseEntity<BaseResponse<ProductInventory>> update(
//            @PathVariable Long id,
//            @Valid @RequestBody ProductInventoryUpdateRequest request) {
//        return success(productInventoryService.update(id, request));
//    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('product.delete')")
    public ResponseEntity<BaseResponse<ProductInventory>> delete(@PathVariable Long id) {
        return success(productInventoryService.delete(id));
    }
}
