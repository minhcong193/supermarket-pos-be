package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.RoleRequest;
import minhtc.vn.supermarketposbackend.dto.request.RoleUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.Role;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.RoleRepository;
import minhtc.vn.supermarketposbackend.service.RoleService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoleServiceImpl implements RoleService {

    private final RoleRepository roleRepository;

    @Override
    public List<Role> findAll() {
        return roleRepository.findAll();
    }

    @Override
    public Role findById(Long id) {
        return roleRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_ROLE_ID));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = Role.class)
    public Role create(RoleRequest roleDto) {
        roleRepository.findByNameIgnoreCase(roleDto.name())
                .ifPresent(role -> {
                            throw new CommonException(CommonErrorCode.DUPLICATE_ROLE);
                });

        return roleRepository.save(Role.builder()
                        .active(true)
                        .name(roleDto.name())
                        .description(roleDto.description())
                .build());
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = Role.class, id = "#id")
    public Role update(Long id, RoleUpdateRequest role) {
        Role existing = findById(id);
        existing.setDescription(role.description());
        existing.setActive(role.active());
        return roleRepository.save(existing);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = Role.class, id = "#id")
    public Role delete(Long id) {
        Role existingRole = roleRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_ROLE_ID));
        existingRole.setActive(false);
        return roleRepository.save(existingRole);
    }
}
