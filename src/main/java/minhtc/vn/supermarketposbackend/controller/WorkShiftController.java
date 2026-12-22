package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.dto.request.ShiftCloseRequest;
import minhtc.vn.supermarketposbackend.dto.request.ShiftOpenRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.dto.response.WorkShiftResponse;
import minhtc.vn.supermarketposbackend.service.WorkShiftService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/shifts")
@RequiredArgsConstructor
public class WorkShiftController extends BaseController {

    private final WorkShiftService workShiftService;

    @PostMapping("/open")
    @PreAuthorize("hasAuthority('shift.create')")
    public ResponseEntity<BaseResponse<WorkShiftResponse>> openShift(
            @Valid @RequestBody ShiftOpenRequest request) {
        return success(workShiftService.openShift(request));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasAuthority('shift.update')")
    public ResponseEntity<BaseResponse<WorkShiftResponse>> closeShift(
            @PathVariable Long id,
            @Valid @RequestBody ShiftCloseRequest request) {
        return success(workShiftService.closeShift(id, request));
    }

    @GetMapping("/current")
    @PreAuthorize("hasAuthority('shift.view')")
    public ResponseEntity<BaseResponse<WorkShiftResponse>> getCurrentShift() {
        return success(workShiftService.getCurrentOpenShift());
    }

    @GetMapping
    @PreAuthorize("hasAuthority('shift.view')")
    public ResponseEntity<BaseResponse<List<WorkShiftResponse>>> getAll() {
        return success(workShiftService.findAllInScope());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('shift.view')")
    public ResponseEntity<BaseResponse<WorkShiftResponse>> getById(@PathVariable Long id) {
        return success(workShiftService.findById(id));
    }
}