package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.request.RoleRequest;
import minhtc.vn.supermarketposbackend.dto.request.RoleUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.entity.Role;
import minhtc.vn.supermarketposbackend.service.RoleService;
import minhtc.vn.supermarketposbackend.util.SecurityContextUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/v1/roles")
@RequiredArgsConstructor
@Slf4j
public class RoleController extends BaseController{
    private final RoleService roleService;

    @PostMapping
    @PreAuthorize("hasAuthority('role.create')")
    public ResponseEntity<BaseResponse<Role>> createRole(@Valid @RequestBody RoleRequest roleDto) {
        return success(roleService.create(roleDto));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('role.view')")
    public ResponseEntity<BaseResponse<List<Role>>> getAll() {
        log.info("my role: {}", SecurityContextUtils.getUsername());
        return success(roleService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('role.view')")
    public ResponseEntity<BaseResponse<Role>> getById(@PathVariable Long id) {
        return success(roleService.findById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('role.update')")
    public ResponseEntity<BaseResponse<Role>> updateRole(@Valid @RequestBody RoleUpdateRequest roleUpdateRequest,
                                                               @PathVariable Long id) {
        return success(roleService.update(id, roleUpdateRequest));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('role.delete')")
    public ResponseEntity<BaseResponse<Role>> deleteRole(@PathVariable Long id) {
        return success(roleService.delete(id));
    }
}
