package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.dto.request.DisposalNoteRequest;
import minhtc.vn.supermarketposbackend.dto.request.ReasonRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.dto.response.DisposalNoteResponse;
import minhtc.vn.supermarketposbackend.service.DisposalNoteService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/disposals")
@RequiredArgsConstructor
public class DisposalNoteController extends BaseController {

    private final DisposalNoteService disposalNoteService;

    @PostMapping
    @PreAuthorize("hasAuthority('disposal.create')")
    public ResponseEntity<BaseResponse<DisposalNoteResponse>> create(
            @Valid @RequestBody DisposalNoteRequest request) {
        return success(disposalNoteService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('disposal.update')")
    public ResponseEntity<BaseResponse<DisposalNoteResponse>> updateDraft(
            @PathVariable Long id,
            @Valid @RequestBody DisposalNoteRequest request) {
        return success(disposalNoteService.updateDraft(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('disposal.update')")
    public ResponseEntity<BaseResponse<String>> deleteDraft(@PathVariable Long id) {
        disposalNoteService.deleteDraft(id);
        return success();
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAuthority('disposal.create')")
    public ResponseEntity<BaseResponse<DisposalNoteResponse>> submit(@PathVariable Long id) {
        return success(disposalNoteService.submitForApproval(id));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAuthority('disposal_approval.update')")
    public ResponseEntity<BaseResponse<DisposalNoteResponse>> approve(@PathVariable Long id) {
        return success(disposalNoteService.approve(id));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAuthority('disposal_approval.update')")
    public ResponseEntity<BaseResponse<DisposalNoteResponse>> reject(
            @PathVariable Long id,
            @Valid @RequestBody ReasonRequest request) {
        return success(disposalNoteService.reject(id, request));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('disposal.view')")
    public ResponseEntity<BaseResponse<List<DisposalNoteResponse>>> getAll() {
        return success(disposalNoteService.findAllInScope());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('disposal.view')")
    public ResponseEntity<BaseResponse<DisposalNoteResponse>> getById(@PathVariable Long id) {
        return success(disposalNoteService.findById(id));
    }
}