package minhtc.vn.supermarketposbackend.service;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.entity.Branch;
import minhtc.vn.supermarketposbackend.entity.Employee;
import minhtc.vn.supermarketposbackend.entity.EmployeeBranch;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.BranchRepository;
import minhtc.vn.supermarketposbackend.repository.EmployeeBranchRepository;
import minhtc.vn.supermarketposbackend.repository.EmployeeRepository;
import minhtc.vn.supermarketposbackend.util.SecurityContextUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Kiểm tra phạm vi chi nhánh và quy tắc bản ghi (R-PQ-08, R-PQ-09) cho các nghiệp vụ bán hàng / kho / báo cáo
 * mà không cần chỉnh sửa module phân quyền hiện hữu.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BranchAccessService {

    private final BranchRepository branchRepository;
    private final EmployeeRepository employeeRepository;
    private final EmployeeBranchRepository employeeBranchRepository;

    public boolean isAdmin() {
        return SecurityContextUtils.hasAuthority("store.update")
                || SecurityContextUtils.hasAuthority("branch.create");
    }

    public boolean canViewCost() {
        return SecurityContextUtils.hasAuthority("product_cost.view");
    }

    public boolean canCloseOtherShift() {
        // R-PQ-08: Người có shift.update khác Thu ngân đóng được ca hộ (VD: QL CN / Admin)
        return isAdmin()
                || SecurityContextUtils.hasAuthority("order.delete")
                || SecurityContextUtils.hasAuthority("report_sales.view")
                || SecurityContextUtils.hasAuthority("staff.update");
    }

    public String getCurrentUsername() {
        return SecurityContextUtils.getUsername().orElse("System");
    }

    public Optional<Employee> findCurrentEmployee() {
        return SecurityContextUtils.getUsername().flatMap(employeeRepository::findByUsername);
    }

    public Employee getCurrentEmployeeOrThrow() {
        return findCurrentEmployee()
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_EMPLOYEE_USERNAME));
    }

    public Set<Long> getAccessibleBranchIds() {
        if (isAdmin()) {
            return branchRepository.findAll().stream()
                    .map(Branch::getId)
                    .collect(Collectors.toSet());
        }
        return findCurrentEmployee()
                .map(emp -> employeeBranchRepository.findAllByEmployeeId(emp.getId()).stream()
                        .map(EmployeeBranch::getBranchId)
                        .collect(Collectors.toSet()))
                .orElse(Set.of());
    }

    /**
     * Request truyền branch_id cụ thể: ngoài phạm vi -> 403 BRANCH_OUT_OF_SCOPE (Section 4 & 12).
     */
    public Branch resolveAndVerifyBranchForRequest(Long requestedBranchId) {
        if (requestedBranchId == null) {
            if (isAdmin()) {
                return branchRepository.findFirstByIsDefaultTrueOrderByIdAsc()
                        .or(() -> branchRepository.findFirstByActiveTrueOrderByIdAsc())
                        .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_BRANCH_ID));
            }
            Set<Long> assigned = getAccessibleBranchIds();
            if (assigned.isEmpty()) {
                throw CommonException.withDetails(CommonErrorCode.BRANCH_OUT_OF_SCOPE, Map.of("branch_id", "none"));
            }
            Long firstAssigned = assigned.iterator().next();
            return branchRepository.findById(firstAssigned)
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_BRANCH_ID));
        }

        Branch branch = branchRepository.findById(requestedBranchId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_BRANCH_ID));

        if (!isAdmin()) {
            Set<Long> assigned = getAccessibleBranchIds();
            if (!assigned.contains(branch.getId())) {
                throw CommonException.withDetails(
                        CommonErrorCode.BRANCH_OUT_OF_SCOPE,
                        Map.of("branch_id", branch.getId())
                );
            }
        }
        return branch;
    }

    /**
     * Section 12 & AC-04: Truy cập bản ghi theo id thuộc chi nhánh ngoài phạm vi trả 404 NOT_FOUND thay vì 403.
     */
    public void assertRecordBranchAccessibleOrNotFound(Long recordBranchId) {
        if (isAdmin()) {
            return;
        }
        Set<Long> assigned = getAccessibleBranchIds();
        if (!assigned.contains(recordBranchId)) {
            throw new CommonException(CommonErrorCode.NOT_FOUND);
        }
    }

    /**
     * R-PQ-09 & AC-08: Không ai tự duyệt phiếu do chính mình lập (kiểm kê, xuất hủy),
     * trừ Admin khi cửa hàng chỉ có một người dùng đang hoạt động.
     */
    public void assertNotSelfApproval(String createdByUsername) {
        String current = getCurrentUsername();
        if (createdByUsername != null && createdByUsername.equalsIgnoreCase(current)) {
            boolean soleAdmin = isAdmin() && employeeRepository.findAllByStatus("active").size() <= 1;
            if (!soleAdmin) {
                throw new CommonException(CommonErrorCode.SELF_APPROVAL_DENIED);
            }
        }
    }
}