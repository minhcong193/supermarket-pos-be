package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.ShiftCloseRequest;
import minhtc.vn.supermarketposbackend.dto.request.ShiftOpenRequest;
import minhtc.vn.supermarketposbackend.dto.response.WorkShiftResponse;
import minhtc.vn.supermarketposbackend.entity.Branch;
import minhtc.vn.supermarketposbackend.entity.Employee;
import minhtc.vn.supermarketposbackend.entity.WorkShift;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.enums.WorkShiftStatus;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.BranchRepository;
import minhtc.vn.supermarketposbackend.repository.WorkShiftRepository;
import minhtc.vn.supermarketposbackend.service.BranchAccessService;
import minhtc.vn.supermarketposbackend.service.StoreConfigService;
import minhtc.vn.supermarketposbackend.service.WorkShiftService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WorkShiftServiceImpl implements WorkShiftService {

    private final WorkShiftRepository workShiftRepository;
    private final BranchRepository branchRepository;
    private final BranchAccessService branchAccessService;
    private final StoreConfigService storeConfigService;

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = WorkShift.class, resultId = "#result.id()")
    public WorkShiftResponse openShift(ShiftOpenRequest request) {
        Branch branch = branchAccessService.resolveAndVerifyBranchForRequest(request.branchId());
        Employee currentEmp = branchAccessService.getCurrentEmployeeOrThrow();

        // R-CA-01: Một nhân viên có tối đa một ca đang mở trên toàn cửa hàng
        Optional<WorkShift> openOpt = workShiftRepository.findFirstByEmployeeIdAndStatus(
                currentEmp.getId(), WorkShiftStatus.OPEN);
        if (openOpt.isPresent()) {
            WorkShift existing = openOpt.get();
            String existingBranchName = branchRepository.findById(existing.getBranchId())
                    .map(Branch::getName).orElse(String.valueOf(existing.getBranchId()));
            throw CommonException.withDetails(
                    CommonErrorCode.SHIFT_ALREADY_OPEN,
                    Map.of("shift_id", existing.getId(), "branch_id", existing.getBranchId()),
                    existingBranchName
            );
        }

        long openingCash = request.openingCash() != null ? request.openingCash() : 0L;
        if (openingCash < 0) {
            throw new CommonException(CommonErrorCode.BAD_REQUEST);
        }

        WorkShift saved = workShiftRepository.save(WorkShift.builder()
                .branchId(branch.getId())
                .employeeId(currentEmp.getId())
                .openedBy(currentEmp.getUsername())
                .status(WorkShiftStatus.OPEN)
                .openingCash(openingCash)
                .cashSalesNet(0L)
                .cashRefunds(0L)
                .expectedCash(openingCash)
                .openedAt(LocalDateTime.now())
                .build());

        return toResponse(saved, branch);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = WorkShift.class, id = "#shiftId", reason = "#request.closeNote()")
    public WorkShiftResponse closeShift(Long shiftId, ShiftCloseRequest request) {
        WorkShift shift = workShiftRepository.findByIdForUpdate(shiftId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));

        branchAccessService.assertRecordBranchAccessibleOrNotFound(shift.getBranchId());

        // R-CA-07: Ca đã đóng không mở lại, không sửa số đếm
        if (shift.getStatus() != WorkShiftStatus.OPEN) {
            throw CommonException.withDetails(
                    CommonErrorCode.INVALID_STATE,
                    Map.of("state", shift.getStatus().name())
            );
        }

        if (request.version() != null && !request.version().equals(shift.getVersion())) {
            throw new CommonException(CommonErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        }

        // R-PQ-08 & R-CA-06: Thu ngân chỉ đóng ca của chính mình; người có shift.update khác Thu ngân đóng hộ được
        Employee currentEmp = branchAccessService.getCurrentEmployeeOrThrow();
        if (!shift.getEmployeeId().equals(currentEmp.getId()) && !branchAccessService.canCloseOtherShift()) {
            throw new CommonException(CommonErrorCode.SHIFT_CLOSE_FORBIDDEN);
        }

        // R-CA-03 & R-CA-04: Dự kiến = đầu ca + tiền mặt thu - tiền hoàn; chênh lệch != 0 bắt buộc ghi chú
        long expected = shift.getOpeningCash() + shift.getCashSalesNet() - shift.getCashRefunds();
        long actual = request.actualCash();
        long diff = actual - expected;

        if (diff != 0L && (request.closeNote() == null || request.closeNote().isBlank())) {
            throw new CommonException(CommonErrorCode.SHIFT_CLOSE_NOTE_REQUIRED);
        }

        shift.setExpectedCash(expected);
        shift.setActualCash(actual);
        shift.setCashDifference(diff);
        shift.setCloseNote(request.closeNote() != null && !request.closeNote().isBlank() ? request.closeNote().trim() : null);
        shift.setStatus(WorkShiftStatus.CLOSED);
        shift.setClosedBy(currentEmp.getUsername());
        shift.setClosedAt(LocalDateTime.now());

        WorkShift saved = workShiftRepository.save(shift);
        return toResponse(saved);
    }

    @Override
    public WorkShiftResponse getCurrentOpenShift() {
        Employee currentEmp = branchAccessService.getCurrentEmployeeOrThrow();
        WorkShift shift = workShiftRepository.findFirstByEmployeeIdAndStatus(currentEmp.getId(), WorkShiftStatus.OPEN)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        return toResponse(shift);
    }

    @Override
    public WorkShiftResponse findById(Long id) {
        WorkShift shift = workShiftRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(shift.getBranchId());
        return toResponse(shift);
    }

    @Override
    public List<WorkShiftResponse> findAllInScope() {
        Set<Long> branchIds = branchAccessService.getAccessibleBranchIds();
        if (branchIds.isEmpty()) {
            return List.of();
        }
        return workShiftRepository.findAllByBranchIdInOrderByOpenedAtDesc(branchIds).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public List<WorkShiftResponse> findOver24HourOpenShifts() {
        Set<Long> branchIds = branchAccessService.getAccessibleBranchIds();
        if (branchIds.isEmpty()) {
            return List.of();
        }
        LocalDateTime threshold = LocalDateTime.now().minusHours(24);
        return workShiftRepository.findAllByBranchIdInAndStatusAndOpenedAtBefore(
                        branchIds, WorkShiftStatus.OPEN, threshold)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public WorkShift requireOpenShift(Long branchId, boolean mandatory) {
        boolean needShift = mandatory
                || Boolean.TRUE.equals(storeConfigService.getOrCreateEntity().getRequireShiftOpen());
        Optional<Employee> empOpt = branchAccessService.findCurrentEmployee();
        if (empOpt.isEmpty()) {
            if (needShift) {
                throw new CommonException(CommonErrorCode.SHIFT_REQUIRED);
            }
            return null;
        }
        Optional<WorkShift> openShift = workShiftRepository
                .findFirstByEmployeeIdAndBranchIdAndStatus(empOpt.get().getId(), branchId, WorkShiftStatus.OPEN);
        if (openShift.isEmpty() && needShift) {
            throw new CommonException(CommonErrorCode.SHIFT_REQUIRED);
        }
        return openShift.orElse(null);
    }

    @Override
    @Transactional
    public void recordCashSale(Long shiftId, long netCashReceived) {
        if (shiftId == null || netCashReceived <= 0) {
            return;
        }
        WorkShift shift = workShiftRepository.findByIdForUpdate(shiftId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_SHIFT_ID));
        shift.setCashSalesNet(shift.getCashSalesNet() + netCashReceived);
        shift.setExpectedCash(shift.getOpeningCash() + shift.getCashSalesNet() - shift.getCashRefunds());
        workShiftRepository.save(shift);
    }

    @Override
    @Transactional
    public void recordCashRefund(Long shiftId, long refundCashAmount) {
        if (shiftId == null || refundCashAmount <= 0) {
            return;
        }
        WorkShift shift = workShiftRepository.findByIdForUpdate(shiftId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_SHIFT_ID));
        shift.setCashRefunds(shift.getCashRefunds() + refundCashAmount);
        shift.setExpectedCash(shift.getOpeningCash() + shift.getCashSalesNet() - shift.getCashRefunds());
        workShiftRepository.save(shift);
    }

    private WorkShiftResponse toResponse(WorkShift shift) {
        Branch branch = branchRepository.findById(shift.getBranchId()).orElse(null);
        return toResponse(shift, branch);
    }

    private WorkShiftResponse toResponse(WorkShift shift, Branch branch) {
        boolean over24h = shift.getStatus() == WorkShiftStatus.OPEN
                && shift.getOpenedAt() != null
                && shift.getOpenedAt().isBefore(LocalDateTime.now().minusHours(24));
        long expected = shift.getOpeningCash() + shift.getCashSalesNet() - shift.getCashRefunds();
        return new WorkShiftResponse(
                shift.getId(),
                shift.getBranchId(),
                branch != null ? branch.getCode() : null,
                branch != null ? branch.getName() : null,
                shift.getEmployeeId(),
                shift.getOpenedBy(),
                shift.getClosedBy(),
                shift.getStatus(),
                shift.getOpeningCash(),
                shift.getCashSalesNet(),
                shift.getCashRefunds(),
                expected,
                shift.getActualCash(),
                shift.getCashDifference(),
                shift.getCloseNote(),
                shift.getOpenedAt(),
                shift.getClosedAt(),
                over24h,
                shift.getVersion()
        );
    }
}