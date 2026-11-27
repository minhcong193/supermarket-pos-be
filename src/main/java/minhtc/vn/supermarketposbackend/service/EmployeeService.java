package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.EmployeeRequest;
import minhtc.vn.supermarketposbackend.dto.request.EmployeeUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.PermissionDto;
import minhtc.vn.supermarketposbackend.entity.Employee;

import java.util.List;

public interface EmployeeService {

    List<Employee> findAll();

    Employee findById(Long id);

    Employee findByEmployeeId(String employeeId);

    List<Employee> findAllByRoleId(Long roleId);

    List<Employee> findAllByStatus(String status);

    Employee create(EmployeeRequest employee);

    Employee update(Long id, EmployeeUpdateRequest employee);

    Employee delete(Long id);

    List<String> getPermissions(String username);

    Employee getEmployee(Long id);
}
