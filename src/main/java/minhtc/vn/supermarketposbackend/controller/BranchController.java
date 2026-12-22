package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.request.BranchAssignEmployeeRequest;
import minhtc.vn.supermarketposbackend.dto.request.BranchCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.BranchDeactivateRequest;
import minhtc.vn.supermarketposbackend.dto.request.BranchUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.dto.response.BranchDeactivateCheckResponse;
import minhtc.vn.supermarketposbackend.dto.response.BranchResponse;
import minhtc.vn.supermarketposbackend.service.BranchService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/branches")
@RequiredArgsConstructor
@Slf4j
public class BranchController extends BaseController {

    private final BranchService branchService;

    @GetMapping
    @PreAuthorize("hasAuthority('branch.view')")
    public ResponseEntity<BaseResponse<List<BranchResponse>>> getAll() {
        return success(branchService.findAccessibleBranches());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('branch.view')")
    public ResponseEntity<BaseResponse<BranchResponse>> getById(@PathVariable Long id) {
        return success(branchService.findById(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('branch.create')")
    public ResponseEntity<BaseResponse<BranchResponse>> create(
            @Valid @RequestBody BranchCreateRequest request) {
        return success(branchService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('branch.update')")
    public ResponseEntity<BaseResponse<BranchResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody BranchUpdateRequest request) {
        return success(branchService.update(id, request));
    }

    @GetMapping("/{id}/deactivate-check")
    @PreAuthorize("hasAuthority('branch.delete')")
    public ResponseEntity<BaseResponse<BranchDeactivateCheckResponse>> checkDeactivate(@PathVariable Long id) {
        return success(branchService.checkDeactivateConditions(id));
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('branch.delete')")
    public ResponseEntity<BaseResponse<BranchResponse>> deactivate(
            @PathVariable Long id,
            @Valid @RequestBody BranchDeactivateRequest request) {
        return success(branchService.deactivate(id, request));
    }

    @PostMapping("/{id}/reactivate")
    @PreAuthorize("hasAuthority('branch.update')")
    public ResponseEntity<BaseResponse<BranchResponse>> reactivate(@PathVariable Long id) {
        return success(branchService.reactivate(id));
    }

    @PostMapping("/{id}/employees")
    @PreAuthorize("hasAuthority('branch.update')")
    public ResponseEntity<BaseResponse<String>> assignEmployee(
            @PathVariable Long id,
            @Valid @RequestBody BranchAssignEmployeeRequest request) {
        branchService.assignEmployee(id, request);
        return success();
    }

    @DeleteMapping("/{id}/employees/{employeeId}")
    @PreAuthorize("hasAuthority('branch.update')")
    public ResponseEntity<BaseResponse<String>> unassignEmployee(
            @PathVariable Long id,
            @PathVariable Long employeeId) {
        branchService.unassignEmployee(id, employeeId);
        return success();
    }
}
