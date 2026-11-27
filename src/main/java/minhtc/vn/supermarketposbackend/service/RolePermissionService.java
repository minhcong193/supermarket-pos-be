package minhtc.vn.supermarketposbackend.service;

import jakarta.validation.Valid;
import minhtc.vn.supermarketposbackend.dto.request.RolePermissionRequest;
import minhtc.vn.supermarketposbackend.dto.request.RoleWithListPermissionRequest;
import minhtc.vn.supermarketposbackend.dto.response.PermissionDto;
import minhtc.vn.supermarketposbackend.dto.response.RolePermissionResponse;
import minhtc.vn.supermarketposbackend.dto.response.RoleWithPermissionsResponse;
import minhtc.vn.supermarketposbackend.entity.RolePermission;

import java.util.List;

public interface RolePermissionService {

    List<RolePermissionResponse> findAll();

    RolePermissionResponse findById(Long id);

    RoleWithPermissionsResponse findAllByRoleId(Long roleId);

    List<RolePermission> findAllByFunctionId(Long functionId);

    RolePermission create(RolePermissionRequest request);

    RolePermission delete(Long id);


    List<String> getMyPermission();

    RoleWithPermissionsResponse linkListPermissionsForRole(@Valid RoleWithListPermissionRequest rolePermissionDto);
}
