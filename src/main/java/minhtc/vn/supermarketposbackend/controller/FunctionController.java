package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.request.FunctionRequest;
import minhtc.vn.supermarketposbackend.dto.request.FunctionUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.entity.Function;
import minhtc.vn.supermarketposbackend.service.FunctionService;
import minhtc.vn.supermarketposbackend.util.SecurityContextUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/functions")
@RequiredArgsConstructor
@Slf4j
public class FunctionController extends BaseController {
    private final FunctionService functionService;

    @PostMapping
    @PreAuthorize("hasAuthority('role.create')")
    public ResponseEntity<BaseResponse<Function>> createFunction(@Valid @RequestBody FunctionRequest functionDto) {
        return success(functionService.create(functionDto));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('role.view')")
    public ResponseEntity<BaseResponse<List<Function>>> getAll() {
        log.info("current user: {}", SecurityContextUtils.getUsername());
        return success(functionService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('role.view')")
    public ResponseEntity<BaseResponse<Function>> getById(@PathVariable Long id) {
        return success(functionService.findById(id));
    }

    @GetMapping("/code/{code}")
    @PreAuthorize("hasAuthority('role.view')")
    public ResponseEntity<BaseResponse<Function>> getByCode(@PathVariable String code) {
        return success(functionService.findByCode(code));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('role.update')")
    public ResponseEntity<BaseResponse<Function>> updateFunction(@PathVariable Long id,
                                                                 @Valid @RequestBody FunctionUpdateRequest functionUpdateRequest) {
        return success(functionService.update(id, functionUpdateRequest));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('role.delete')")
    public ResponseEntity<BaseResponse<Function>> deleteFunction(@PathVariable Long id) {
        return success(functionService.delete(id));
    }
}
