package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.BranchAssignEmployeeRequest;
import minhtc.vn.supermarketposbackend.dto.request.BranchCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.BranchDeactivateRequest;
import minhtc.vn.supermarketposbackend.dto.request.BranchUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BranchDeactivateCheckResponse;
import minhtc.vn.supermarketposbackend.dto.response.BranchResponse;
import minhtc.vn.supermarketposbackend.entity.*;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.BranchCodeGenerator;
import minhtc.vn.supermarketposbackend.service.BranchOperationalGuard;
import minhtc.vn.supermarketposbackend.service.BranchService;
import minhtc.vn.supermarketposbackend.service.StoreConfigService;
import minhtc.vn.supermarketposbackend.util.SecurityContextUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BranchServiceImpl implements BranchService {

    private final BranchRepository branchRepository;
    private final WarehouseRepository warehouseRepository;
    private final EmployeeBranchRepository employeeBranchRepository;
    private final EmployeeRepository employeeRepository;
    private final ProductInventoryRepository productInventoryRepository;
    private final StoreConfigService storeConfigService;
    private final BranchCodeGenerator branchCodeGenerator;
    private final BranchOperationalGuard branchOperationalGuard;

    @Override
    public List<BranchResponse> findAccessibleBranches() {
        List<Branch> branches;
        if (isAdminUser()) {
            branches = branchRepository.findAll();
        } else {
            Set<Long> assignedIds = getAssignedBranchIdsForCurrentUser();
            branches = assignedIds.isEmpty() ? List.of() : branchRepository.findAllById(assignedIds);
        }
        return branches.stream().map(this::toResponse).toList();
    }

    @Override
    public BranchResponse findById(Long id) {
        Branch branch = getBranchEntity(id);
        if (!isAdminUser()) {
            Set<Long> assignedIds = getAssignedBranchIdsForCurrentUser();
            if (!assignedIds.contains(branch.getId())) {
                throw new CommonException(CommonErrorCode.BRANCH_ACCESS_DENIED);
            }
        }
        return toResponse(branch);
    }

    @Override
    public Branch getDefaultOrFirstActiveBranch() {
        return branchRepository.findFirstByIsDefaultTrueOrderByIdAsc()
                .or(() -> branchRepository.findFirstByActiveTrueOrderByIdAsc())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_BRANCH_ID));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = Branch.class, resultId = "#result.id()")
    public BranchResponse create(BranchCreateRequest request) {
        StoreConfig store = storeConfigService.getOrCreateEntity();
        long activeBranches = branchRepository.countByActiveTrue();
        int maxAllowed = store.getMaxActiveBranches() != null ? store.getMaxActiveBranches() : 1;
        if (activeBranches >= maxAllowed) {
            throw new CommonException(CommonErrorCode.BRANCH_LIMIT_EXCEEDED, maxAllowed);
        }

        String trimmedName = request.name().trim();
        if (branchRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new CommonException(CommonErrorCode.DUPLICATE_BRANCH_NAME);
        }

        boolean shouldBeDefault = Boolean.TRUE.equals(request.isDefault()) || branchRepository.count() == 0;
        if (shouldBeDefault) {
            clearCurrentDefaultBranch(null);
        }

        String code = branchCodeGenerator.generate();
        Branch saved = branchRepository.save(Branch.builder()
                .code(code)
                .name(trimmedName)
                .phone(trimToNull(request.phone()))
                .province(trimToNull(request.province()))
                .ward(trimToNull(request.ward()))
                .addressDetail(trimToNull(request.addressDetail()))
                .isDefault(shouldBeDefault)
                .active(true)
                .build());

        // HT-04: Hệ thống tạo chi nhánh kèm 1 kho
        Warehouse warehouse = warehouseRepository.save(Warehouse.builder()
                .branchId(saved.getId())
                .code("KHO-" + saved.getCode())
                .name("Kho " + saved.getName())
                .active(true)
                .build());

        return toResponse(saved, warehouse);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = Branch.class, id = "#id")
    public BranchResponse update(Long id, BranchUpdateRequest request) {
        Branch existing = getBranchEntity(id);
        checkVersion(existing.getVersion(), request.version());

        String trimmedName = request.name().trim();
        if (!existing.getName().equalsIgnoreCase(trimmedName)
                && branchRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new CommonException(CommonErrorCode.DUPLICATE_BRANCH_NAME);
        }

        existing.setName(trimmedName);
        existing.setPhone(trimToNull(request.phone()));
        existing.setProvince(trimToNull(request.province()));
        existing.setWard(trimToNull(request.ward()));
        existing.setAddressDetail(trimToNull(request.addressDetail()));

        if (Boolean.TRUE.equals(request.isDefault()) && !Boolean.TRUE.equals(existing.getIsDefault())) {
            clearCurrentDefaultBranch(existing.getId());
            existing.setIsDefault(true);
        }

        Branch saved = branchRepository.save(existing);
        return toResponse(saved);
    }

    @Override
    public BranchDeactivateCheckResponse checkDeactivateConditions(Long id) {
        Branch branch = getBranchEntity(id);

        List<BranchDeactivateCheckResponse.DeactivateCondition> conditions = new ArrayList<>();

        // 1. Không phải chi nhánh mặc định hoặc chi nhánh hoạt động cuối cùng
        boolean isDefault = Boolean.TRUE.equals(branch.getIsDefault());
        long activeCount = branchRepository.countByActiveTrue();
        boolean notLastOrDefault = !isDefault && activeCount > 1;
        String defaultDetail = isDefault
                ? "Không thể ngừng hoạt động chi nhánh mặc định"
                : (activeCount <= 1 ? "Không thể ngừng hoạt động chi nhánh cuối cùng đang hoạt động" : "Đạt điều kiện");
        conditions.add(new BranchDeactivateCheckResponse.DeactivateCondition(
                "not_last_or_default",
                "Không phải chi nhánh cuối cùng / mặc định",
                notLastOrDefault,
                notLastOrDefault ? 0L : 1L,
                defaultDetail,
                "/api/v1/branches"
        ));

        // 2. Tồn kho tại chi nhánh = 0
        long nonZeroStockProducts = productInventoryRepository.countProductsWithNonZeroStockByBranchId(id);
        boolean zeroInventory = nonZeroStockProducts == 0;
        String inventoryDetail = zeroInventory
                ? "Tồn kho bằng 0"
                : "Còn " + nonZeroStockProducts + " sản phẩm có tồn";
        conditions.add(new BranchDeactivateCheckResponse.DeactivateCondition(
                "zero_inventory",
                "Tồn kho bằng 0",
                zeroInventory,
                nonZeroStockProducts,
                inventoryDetail,
                "/api/v1/product-inventories/branch/" + id + "?hasStock=true"
        ));

        // 3. Không có ca mở
        long openShifts = branchOperationalGuard.countOpenShifts(id);
        boolean noOpenShifts = openShifts == 0;
        conditions.add(new BranchDeactivateCheckResponse.DeactivateCondition(
                "no_open_shift",
                "Không có ca bán hàng đang mở",
                noOpenShifts,
                openShifts,
                noOpenShifts ? "Không có ca đang mở" : "Còn " + openShifts + " ca đang mở",
                "/api/v1/shifts?branchId=" + id + "&status=OPEN"
        ));

        // 4. Không có phiếu kho dở dang
        long pendingStockDocs = branchOperationalGuard.countPendingStockDocuments(id);
        boolean noPendingDocs = pendingStockDocs == 0;
        conditions.add(new BranchDeactivateCheckResponse.DeactivateCondition(
                "no_pending_stock_document",
                "Không có phiếu kho dở dang",
                noPendingDocs,
                pendingStockDocs,
                noPendingDocs ? "Không có phiếu kho dở dang" : "Còn " + pendingStockDocs + " phiếu kho dở dang",
                "/api/v1/stock-documents?branchId=" + id + "&status=DRAFT"
        ));

        // 5. Không có nhân viên chỉ thuộc riêng chi nhánh đó
        long exclusiveEmployees = employeeBranchRepository.countExclusiveActiveEmployeesByBranchId(id);
        boolean noExclusiveEmployees = exclusiveEmployees == 0;
        conditions.add(new BranchDeactivateCheckResponse.DeactivateCondition(
                "no_exclusive_employees",
                "Không có nhân viên chỉ thuộc riêng chi nhánh này",
                noExclusiveEmployees,
                exclusiveEmployees,
                noExclusiveEmployees ? "Không có nhân viên phụ thuộc duy nhất chi nhánh này"
                        : "Còn " + exclusiveEmployees + " nhân viên chỉ thuộc riêng chi nhánh này",
                "/api/v1/employees?branchId=" + id
        ));

        boolean canDeactivate = conditions.stream().allMatch(BranchDeactivateCheckResponse.DeactivateCondition::passed);

        return new BranchDeactivateCheckResponse(
                branch.getId(),
                branch.getCode(),
                branch.getName(),
                canDeactivate,
                conditions
        );
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = Branch.class, id = "#id")
    public BranchResponse deactivate(Long id, BranchDeactivateRequest request) {
        Branch branch = getBranchEntity(id);
        if (!Boolean.TRUE.equals(branch.getActive())) {
            throw new CommonException(CommonErrorCode.BRANCH_ALREADY_INACTIVE);
        }

        // Gõ lại tên chi nhánh để xác nhận
        if (request == null || request.confirmBranchName() == null
                || !branch.getName().trim().equals(request.confirmBranchName().trim())) {
            throw new CommonException(CommonErrorCode.BRANCH_CONFIRM_NAME_MISMATCH);
        }

        BranchDeactivateCheckResponse check = checkDeactivateConditions(id);
        if (!check.canDeactivate()) {
            String reasons = check.conditions().stream()
                    .filter(c -> !c.passed())
                    .map(BranchDeactivateCheckResponse.DeactivateCondition::detail)
                    .collect(Collectors.joining("; "));
            throw new CommonException(CommonErrorCode.BRANCH_DEACTIVATE_NOT_ALLOWED, reasons);
        }

        branch.setActive(false);
        Branch saved = branchRepository.save(branch);

        warehouseRepository.findByBranchId(id).ifPresent(wh -> {
            wh.setActive(false);
            warehouseRepository.save(wh);
        });

        return toResponse(saved);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = Branch.class, id = "#id")
    public BranchResponse reactivate(Long id) {
        Branch branch = getBranchEntity(id);
        if (Boolean.TRUE.equals(branch.getActive())) {
            throw new CommonException(CommonErrorCode.BRANCH_ALREADY_ACTIVE);
        }

        StoreConfig store = storeConfigService.getOrCreateEntity();
        long activeBranches = branchRepository.countByActiveTrue();
        int maxAllowed = store.getMaxActiveBranches() != null ? store.getMaxActiveBranches() : 1;
        if (activeBranches >= maxAllowed) {
            throw new CommonException(CommonErrorCode.BRANCH_LIMIT_EXCEEDED, maxAllowed);
        }

        branch.setActive(true);
        Branch saved = branchRepository.save(branch);

        warehouseRepository.findByBranchId(id).ifPresent(wh -> {
            wh.setActive(true);
            warehouseRepository.save(wh);
        });

        return toResponse(saved);
    }

    @Override
    @Transactional
    public void assignEmployee(Long branchId, BranchAssignEmployeeRequest request) {
        getBranchEntity(branchId);
        employeeRepository.findById(request.employeeId())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_EMPLOYEE_ID));

        Optional<EmployeeBranch> existing = employeeBranchRepository
                .findByEmployeeIdAndBranchId(request.employeeId(), branchId);
        if (existing.isPresent()) {
            if (request.isPrimary() != null) {
                existing.get().setIsPrimary(request.isPrimary());
                employeeBranchRepository.save(existing.get());
            }
            return;
        }

        employeeBranchRepository.save(EmployeeBranch.builder()
                .employeeId(request.employeeId())
                .branchId(branchId)
                .isPrimary(Boolean.TRUE.equals(request.isPrimary()))
                .build());
    }

    @Override
    @Transactional
    public void unassignEmployee(Long branchId, Long employeeId) {
        getBranchEntity(branchId);
        employeeBranchRepository.deleteByEmployeeIdAndBranchId(employeeId, branchId);
    }

    private Branch getBranchEntity(Long id) {
        return branchRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_BRANCH_ID));
    }

    private void clearCurrentDefaultBranch(Long excludeId) {
        branchRepository.findFirstByIsDefaultTrueOrderByIdAsc().ifPresent(current -> {
            if (excludeId == null || !current.getId().equals(excludeId)) {
                current.setIsDefault(false);
                branchRepository.save(current);
            }
        });
    }

    private boolean isAdminUser() {
        return SecurityContextUtils.hasAuthority("branch.create")
                || SecurityContextUtils.hasAuthority("store.update");
    }

    private Set<Long> getAssignedBranchIdsForCurrentUser() {
        Optional<String> usernameOpt = SecurityContextUtils.getUsername();
        if (usernameOpt.isEmpty()) {
            return Set.of();
        }
        return employeeRepository.findByUsername(usernameOpt.get())
                .map(emp -> employeeBranchRepository.findAllByEmployeeId(emp.getId()).stream()
                        .map(EmployeeBranch::getBranchId)
                        .collect(Collectors.toSet()))
                .orElse(Set.of());
    }

    private void checkVersion(Long currentVersion, Long requestedVersion) {
        if (requestedVersion != null && !requestedVersion.equals(currentVersion)) {
            throw new CommonException(CommonErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        }
    }

    private BranchResponse toResponse(Branch branch) {
        Warehouse wh = warehouseRepository.findByBranchId(branch.getId()).orElse(null);
        return toResponse(branch, wh);
    }

    private BranchResponse toResponse(Branch branch, Warehouse wh) {
        return new BranchResponse(
                branch.getId(),
                branch.getCode(),
                branch.getName(),
                branch.getPhone(),
                branch.getProvince(),
                branch.getWard(),
                branch.getAddressDetail(),
                StoreConfigServiceImpl.buildFullAddress(branch.getAddressDetail(), branch.getWard(), branch.getProvince()),
                branch.getIsDefault(),
                branch.getActive(),
                branch.getVersion(),
                wh != null ? wh.getId() : null,
                wh != null ? wh.getCode() : null,
                wh != null ? wh.getName() : null,
                branch.getCreatedAt(),
                branch.getUpdatedAt()
        );
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
