package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.request.UnitCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.UnitUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.entity.Unit;
import minhtc.vn.supermarketposbackend.service.UnitService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/units")
@RequiredArgsConstructor
@Slf4j
public class UnitController extends BaseController {

    private final UnitService unitService;

    @PostMapping
    @PreAuthorize("hasAuthority('product.create')")
    public ResponseEntity<BaseResponse<Unit>> create(
            @Valid @RequestBody UnitCreateRequest request) {
        return success(unitService.create(request));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<List<Unit>>> getAll() {
        return success(unitService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<Unit>> getById(@PathVariable Long id) {
        return success(unitService.findById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('product.update')")
    public ResponseEntity<BaseResponse<Unit>> update(
            @PathVariable Long id,
            @Valid @RequestBody UnitUpdateRequest request) {
        return success(unitService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('product.delete')")
    public ResponseEntity<BaseResponse<Unit>> delete(@PathVariable Long id) {
        return success(unitService.delete(id));
    }
}
