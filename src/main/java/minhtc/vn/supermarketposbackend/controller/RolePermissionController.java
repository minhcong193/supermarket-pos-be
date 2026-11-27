package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.request.RolePermissionRequest;
import minhtc.vn.supermarketposbackend.dto.request.RoleWithListPermissionRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.dto.response.PermissionDto;
import minhtc.vn.supermarketposbackend.dto.response.RolePermissionResponse;
import minhtc.vn.supermarketposbackend.dto.response.RoleWithPermissionsResponse;
import minhtc.vn.supermarketposbackend.entity.RolePermission;
import minhtc.vn.supermarketposbackend.service.RolePermissionService;
import minhtc.vn.supermarketposbackend.util.SecurityContextUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/role-permissions")
@RequiredArgsConstructor
@Slf4j
public class RolePermissionController extends BaseController {
    private final RolePermissionService rolePermissionService;

    @PostMapping
    @PreAuthorize("hasAuthority('role.create')")
    public ResponseEntity<BaseResponse<RolePermission>> createRolePermission(
            @Valid @RequestBody RolePermissionRequest rolePermissionDto) {
        return success(rolePermissionService.create(rolePermissionDto));
    }

    @PostMapping("/role")
    @PreAuthorize("hasAuthority('role.create')")
    public ResponseEntity<BaseResponse<RoleWithPermissionsResponse>> linkListPermissionsForRole(
            @Valid @RequestBody RoleWithListPermissionRequest rolePermissionDto) {
        return success(rolePermissionService.linkListPermissionsForRole(rolePermissionDto));
    }

    @GetMapping("/me")
    public ResponseEntity<BaseResponse<List<String>>> getMyPermission() {
        return success(rolePermissionService.getMyPermission());
    }

    @GetMapping
    @PreAuthorize("hasAuthority('role.view')")
    public ResponseEntity<BaseResponse<List<RolePermissionResponse>>> getAll() {
        log.info("current user: {}", SecurityContextUtils.getUsername());
        return success(rolePermissionService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('role.view')")
    public ResponseEntity<BaseResponse<RolePermissionResponse>> getById(@PathVariable Long id) {
        return success(rolePermissionService.findById(id));
    }

    @GetMapping("/role/{roleId}")
    @PreAuthorize("hasAuthority('role.view')")
    public ResponseEntity<BaseResponse<RoleWithPermissionsResponse>> getByRoleId(@PathVariable Long roleId) {
        return success(rolePermissionService.findAllByRoleId(roleId));
    }

    @GetMapping("/function/{functionId}")
    @PreAuthorize("hasAuthority('role.view')")
    public ResponseEntity<BaseResponse<List<RolePermission>>> getByFunctionId(@PathVariable Long functionId) {
        return success(rolePermissionService.findAllByFunctionId(functionId));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('role.delete')")
    public ResponseEntity<BaseResponse<RolePermission>> deleteRolePermission(@PathVariable Long id) {
        return success(rolePermissionService.delete(id));
    }
}
