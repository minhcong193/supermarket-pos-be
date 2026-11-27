package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.RoleRequest;
import minhtc.vn.supermarketposbackend.dto.request.RoleUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.Role;

import java.util.List;

public interface RoleService {

    List<Role> findAll();

    Role findById(Long id);

    Role create(RoleRequest roleDto);

    Role update(Long id, RoleUpdateRequest role);

    Role delete(Long id);
}
