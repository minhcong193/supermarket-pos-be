package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.request.ProductGroupCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductGroupUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.entity.ProductGroup;
import minhtc.vn.supermarketposbackend.service.ProductGroupService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/product-groups")
@RequiredArgsConstructor
@Slf4j
public class ProductGroupController extends BaseController {

    private final ProductGroupService productGroupService;

    @PostMapping
    @PreAuthorize("hasAuthority('product.create')")
    public ResponseEntity<BaseResponse<ProductGroup>> create(
            @Valid @RequestBody ProductGroupCreateRequest request) {
        return success(productGroupService.create(request));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<List<ProductGroup>>> getAll() {
        return success(productGroupService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<ProductGroup>> getById(@PathVariable Long id) {
        return success(productGroupService.findById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('product.update')")
    public ResponseEntity<BaseResponse<ProductGroup>> update(
            @PathVariable Long id,
            @Valid @RequestBody ProductGroupUpdateRequest request) {
        return success(productGroupService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('product.delete')")
    public ResponseEntity<BaseResponse<ProductGroup>> delete(
            @PathVariable Long id,
            @RequestParam(required = false) Long transferToGroupId) {
        return success(productGroupService.delete(id, transferToGroupId));
    }
}
