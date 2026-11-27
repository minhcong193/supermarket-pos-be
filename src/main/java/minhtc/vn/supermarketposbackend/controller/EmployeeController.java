package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.request.EmployeeRequest;
import minhtc.vn.supermarketposbackend.dto.request.EmployeeUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.dto.response.PermissionDto;
import minhtc.vn.supermarketposbackend.entity.Employee;
import minhtc.vn.supermarketposbackend.service.EmployeeService;
import minhtc.vn.supermarketposbackend.util.SecurityContextUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/employees")
@RequiredArgsConstructor
@Slf4j
public class EmployeeController extends BaseController {
    private final EmployeeService employeeService;

    @PostMapping
    @PreAuthorize("hasAuthority('staff.create')")
    public ResponseEntity<BaseResponse<Employee>> createEmployee(
            @Valid @RequestBody EmployeeRequest employeeDto) {
        return success(employeeService.create(employeeDto));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('staff.view')")
    public ResponseEntity<BaseResponse<List<Employee>>> getAll() {
        log.info("current user: {}", SecurityContextUtils.getUsername());
        return success(employeeService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('staff.view')")
    public ResponseEntity<BaseResponse<Employee>> getById(@PathVariable Long id) {
        return success(employeeService.getEmployee(id));
    }

    @GetMapping("/username/{username}")
    @PreAuthorize("hasAuthority('staff.view')")
    public ResponseEntity<BaseResponse<Employee>> getByUsername(@PathVariable String username) {
        return success(employeeService.findByEmployeeId(username));
    }

    @GetMapping("/role/{roleId}")
    @PreAuthorize("hasAuthority('staff.view')")
    public ResponseEntity<BaseResponse<List<Employee>>> getByRoleId(@PathVariable Long roleId) {
        return success(employeeService.findAllByRoleId(roleId));
    }

    @GetMapping("/status/{status}")
    @PreAuthorize("hasAuthority('staff.view')")
    public ResponseEntity<BaseResponse<List<Employee>>> getByStatus(@PathVariable String status) {
        return success(employeeService.findAllByStatus(status));
    }

    @GetMapping("/permissions/{username}")
    @PreAuthorize("hasAuthority('staff.view')")
    public ResponseEntity<BaseResponse<List<String>>> getPermissions(@PathVariable String username) {
        return success(employeeService.getPermissions(username));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('staff.update')")
    public ResponseEntity<BaseResponse<Employee>> updateEmployee(@PathVariable Long id,
                                                                 @Valid @RequestBody EmployeeUpdateRequest employeeUpdateRequest) {
        return success(employeeService.update(id, employeeUpdateRequest));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('staff.delete')")
    public ResponseEntity<BaseResponse<Employee>> deleteEmployee(@PathVariable Long id) {
        return success(employeeService.delete(id));
    }
}
