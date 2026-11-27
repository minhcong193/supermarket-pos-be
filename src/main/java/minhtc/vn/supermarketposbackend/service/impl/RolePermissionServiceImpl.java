package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.RolePermissionRequest;
import minhtc.vn.supermarketposbackend.dto.request.RoleWithListPermissionRequest;
import minhtc.vn.supermarketposbackend.dto.response.RolePermissionResponse;
import minhtc.vn.supermarketposbackend.dto.response.RoleWithPermissionsResponse;
import minhtc.vn.supermarketposbackend.entity.Action;
import minhtc.vn.supermarketposbackend.entity.Function;
import minhtc.vn.supermarketposbackend.entity.Role;
import minhtc.vn.supermarketposbackend.entity.RolePermission;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.ActionRepository;
import minhtc.vn.supermarketposbackend.repository.FunctionRepository;
import minhtc.vn.supermarketposbackend.repository.RolePermissionRepository;
import minhtc.vn.supermarketposbackend.repository.RoleRepository;
import minhtc.vn.supermarketposbackend.service.EmployeeService;
import minhtc.vn.supermarketposbackend.service.RolePermissionService;
import minhtc.vn.supermarketposbackend.util.SecurityContextUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RolePermissionServiceImpl implements RolePermissionService {

    private final RolePermissionRepository rolePermissionRepository;
    private final RoleRepository roleRepository;
    private final FunctionRepository functionRepository;
    private final ActionRepository actionRepository;
    private final EmployeeService employeeService;

    @Override
    public List<RolePermissionResponse> findAll() {
        return rolePermissionRepository.findAll()
                .stream().map(mappingResponse()).collect(Collectors.toUnmodifiableList());
    }

    @Override
    public RolePermissionResponse findById(Long id) {
        return rolePermissionRepository.findById(id)
                .map(mappingResponse())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_ROLE_PERMISSION_ID));
    }

    @Override
    public RoleWithPermissionsResponse findAllByRoleId(Long roleId) {
        // 1. Lấy data từ DB
        var rolePermissions = rolePermissionRepository.findAllByRoleId(roleId);

        // 2. Xử lý trường hợp không tìm thấy Role nào
        if (rolePermissions.isEmpty()) {
            throw new CommonException(CommonErrorCode.NOT_EXISTS_ROLE_ID);
            // Hoặc return null tuỳ logic dự án của bạn
        }

        // 4. Lọc ra danh sách các permissions
        // 5. Trả về kết quả gom cục
        return buildRoleWithPermissionResponse(rolePermissions);
    }

    @Override
    public List<RolePermission> findAllByFunctionId(Long functionId) {
        return rolePermissionRepository.findAllByFunctionId(functionId);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = RolePermission.class)
    public RolePermission create(RolePermissionRequest request) {
        return rolePermissionRepository.save(buildRolePermission(request, true));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = RolePermission.class, id = "#id")
    public RolePermission delete(Long id) {
        RolePermission existing = findRolePermissionById(id);
        rolePermissionRepository.delete(existing);
        return existing;
    }

    @Override
    public List<String> getMyPermission() {
        return employeeService.getPermissions(SecurityContextUtils.getUsername()
                .orElseThrow(() -> new CommonException(CommonErrorCode.ROLE_NOTNULL)));
    }

    @Override
    @Transactional
//    @Audited(action = AuditAction.CREATE, entityClass = RolePermission.class, resultId = "#result.rolePermissionIds[0]", resultIds = "#result.rolePermissionIds")
    public RoleWithPermissionsResponse linkListPermissionsForRole(RoleWithListPermissionRequest rolePermissionDto) {
        // 1. check xem role đã tồn tại chưa
        if (!roleRepository.existsById(rolePermissionDto.roleId()))
            throw new CommonException(CommonErrorCode.NOT_EXISTS_ROLE_ID);

        // 1.2 Tạo list permission mới, nếu có function hoặc action nào lỗi thì throw lỗi
        List<RolePermission> rolePermissions = rolePermissionDto.permissions().stream().flatMap(functionAction ->
            functionAction.actionIds().stream().map(action ->
                    buildRolePermission(new RolePermissionRequest(rolePermissionDto.roleId(),
                            functionAction.functionId(),
                            action), false))

        ).toList();

        // 2. unlink giữa role và permission cũ
        rolePermissionRepository.deleteAllByRoleId(rolePermissionDto.roleId());

        // 3. saveAll list permission mới
        // 4. mapping sang RoleWithPermissionsResponse
        return buildRoleWithPermissionResponse(rolePermissionRepository.saveAll(rolePermissions));
    }

    private RolePermission buildRolePermission(RolePermissionRequest request, boolean checkExisting) {
        roleRepository.findById(request.roleId())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_ROLE_ID));

        functionRepository.findById(request.functionId())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_FUNCTION_ID));

        actionRepository.findById(request.actionId())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_ACTION_ID));

        if (checkExisting && rolePermissionRepository.existsByRoleIdAndFunctionIdAndActionId(
                request.roleId(), request.functionId(), request.actionId())) {
            throw new CommonException(CommonErrorCode.DUPLICATE_ROLE_PERMISSION);
        }

        return RolePermission.builder()
                .roleId(request.roleId())
                .functionId(request.functionId())
                .actionId(request.actionId())
                .build();
    }

    private RolePermission findRolePermissionById(Long id) {
        return rolePermissionRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_ROLE_PERMISSION_ID));

    }

    private RoleWithPermissionsResponse buildRoleWithPermissionResponse(List<RolePermission> rolePermissions) {
        var permissionsList = rolePermissions.stream()
                .map(mappingResponse())
                .map(res -> res.function() + "." + res.action()) // Bóc lấy cái permission bên trong
                .collect(Collectors.toList());

        var rolePermissionResponse = rolePermissions.stream()
                .map(mappingResponse())
                .findFirst();
        return new RoleWithPermissionsResponse(
                rolePermissions.stream()
                        .map(RolePermission::getId)
                        .toList(),
                rolePermissionResponse
                        .map(RolePermissionResponse::role) // Bóc lấy role an toàn (nếu có data thì mới bóc)
                        .orElse(null),                     // Nếu list rỗng thì trả về null cho thuộc tính role
                permissionsList                            // Danh sách permission
        );
    }

    private java.util.function.Function<RolePermission, RolePermissionResponse> mappingResponse() {
        return (rolePermission) -> {
            Role role = roleRepository.findById(rolePermission.getRoleId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_ROLE_ID));
            Function function = functionRepository.findById(rolePermission.getFunctionId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_FUNCTION_ID));
            Action action = actionRepository.findById(rolePermission.getActionId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_ACTION_ID));
            return new RolePermissionResponse(rolePermission.getId(), role.getName(), function.getCode(), action.getCode());
        };
    }
}
