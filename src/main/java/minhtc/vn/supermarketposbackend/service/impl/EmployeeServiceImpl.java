package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.dto.request.EmployeeRequest;
import minhtc.vn.supermarketposbackend.dto.request.EmployeeUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.PermissionDto;
import minhtc.vn.supermarketposbackend.entity.Employee;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.EmployeeRepository;
import minhtc.vn.supermarketposbackend.repository.RoleRepository;
import minhtc.vn.supermarketposbackend.service.EmployeeService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EmployeeServiceImpl implements EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final RoleRepository roleRepository;

    @Override
    public List<Employee> findAll() {
        return employeeRepository.findAll();
    }

    @Override
    public Employee findById(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_EMPLOYEE_ID));
    }

    @Override
    public Employee findByEmployeeId(String username) {
        return employeeRepository.findByUsername(username)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_EMPLOYEE_USERNAME));
    }

    @Override
    public List<Employee> findAllByRoleId(Long roleId) {
        return employeeRepository.findAllByRoleId(roleId);
    }

    @Override
    public List<Employee> findAllByStatus(String status) {
        return employeeRepository.findAllByStatus(status);
    }

    @Override
    @Transactional
    public Employee create(EmployeeRequest employee) {
        roleRepository.findById(employee.roleId())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_ROLE_ID,
                        employee.roleId()));

        if (employeeRepository.existsByUsername(employee.username()))
            throw new CommonException(CommonErrorCode.DUPLICATE_USERNAME);

        return employeeRepository.save(Employee.builder()
                .name(employee.name())
                .username(employee.username())
                .roleId(employee.roleId())
                .status("active")
                .build());
    }

    @Override
    @Transactional
    public Employee update(Long id, EmployeeUpdateRequest employee) {
        Employee existing = getEmployee(id);
        roleRepository.findById(employee.roleId())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_ROLE_ID));

        existing.setName(employee.name());
        existing.setRoleId(employee.roleId());
        existing.setStatus(employee.status());
        return employeeRepository.save(existing);
    }

    @Override
    @Transactional
    public Employee delete(Long id) {
        Employee existing = getEmployee(id);
        existing.setStatus("offboarded");
        return employeeRepository.save(existing);
    }

    @Override
    public List<String> getPermissions(String username) {
        return employeeRepository.getPermission(username);
    }

    @Override
    public Employee getEmployee(Long id) {
        return findById(id);
    }
}
