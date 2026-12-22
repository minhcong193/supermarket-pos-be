package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.dto.request.SupplierRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.entity.Supplier;
import minhtc.vn.supermarketposbackend.service.SupplierService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/suppliers")
@RequiredArgsConstructor
public class SupplierController extends BaseController {

    private final SupplierService supplierService;

    @GetMapping
    @PreAuthorize("hasAuthority('supplier.view')")
    public ResponseEntity<BaseResponse<List<Supplier>>> search(
            @RequestParam(required = false) String keyword) {
        return success(supplierService.search(keyword));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('supplier.view')")
    public ResponseEntity<BaseResponse<Supplier>> getById(@PathVariable Long id) {
        return success(supplierService.findById(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('supplier.create')")
    public ResponseEntity<BaseResponse<Supplier>> create(@Valid @RequestBody SupplierRequest request) {
        return success(supplierService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('supplier.update')")
    public ResponseEntity<BaseResponse<Supplier>> update(
            @PathVariable Long id,
            @Valid @RequestBody SupplierRequest request) {
        return success(supplierService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('supplier.delete')")
    public ResponseEntity<BaseResponse<Supplier>> delete(@PathVariable Long id) {
        return success(supplierService.delete(id));
    }
}