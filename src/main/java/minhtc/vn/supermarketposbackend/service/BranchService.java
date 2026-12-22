package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.BranchAssignEmployeeRequest;
import minhtc.vn.supermarketposbackend.dto.request.BranchCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.BranchDeactivateRequest;
import minhtc.vn.supermarketposbackend.dto.request.BranchUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BranchDeactivateCheckResponse;
import minhtc.vn.supermarketposbackend.dto.response.BranchResponse;
import minhtc.vn.supermarketposbackend.entity.Branch;

import java.util.List;

public interface BranchService {

    List<BranchResponse> findAccessibleBranches();

    BranchResponse findById(Long id);

    Branch getDefaultOrFirstActiveBranch();

    BranchResponse create(BranchCreateRequest request);

    BranchResponse update(Long id, BranchUpdateRequest request);

    BranchDeactivateCheckResponse checkDeactivateConditions(Long id);

    BranchResponse deactivate(Long id, BranchDeactivateRequest request);

    BranchResponse reactivate(Long id);

    void assignEmployee(Long branchId, BranchAssignEmployeeRequest request);

    void unassignEmployee(Long branchId, Long employeeId);
}