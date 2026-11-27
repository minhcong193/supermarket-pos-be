package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.request.ActionRequest;
import minhtc.vn.supermarketposbackend.dto.request.ActionUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.entity.Action;
import minhtc.vn.supermarketposbackend.service.ActionService;
import minhtc.vn.supermarketposbackend.util.SecurityContextUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/actions")
@RequiredArgsConstructor
@Slf4j
public class ActionController extends BaseController {
    private final ActionService actionService;

    @PostMapping
    @PreAuthorize("hasAuthority('role.create')")
    public ResponseEntity<BaseResponse<Action>> createAction(@Valid @RequestBody ActionRequest actionDto) {
        return success(actionService.create(actionDto));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('role.view')")
    public ResponseEntity<BaseResponse<List<Action>>> getAll() {
        log.info("current user: {}", SecurityContextUtils.getUsername());
        return success(actionService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('role.view')")
    public ResponseEntity<BaseResponse<Action>> getById(@PathVariable Long id) {
        return success(actionService.findById(id));
    }

    @GetMapping("/code/{code}")
    @PreAuthorize("hasAuthority('role.view')")
    public ResponseEntity<BaseResponse<Action>> getByCode(@PathVariable String code) {
        return success(actionService.findByCode(code));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('role.update')")
    public ResponseEntity<BaseResponse<Action>> updateAction(@PathVariable Long id,
                                                             @Valid @RequestBody ActionUpdateRequest actionUpdateRequest) {
        return success(actionService.update(id, actionUpdateRequest));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('role.delete')")
    public ResponseEntity<BaseResponse<Action>> deleteAction(@PathVariable Long id) {
        return success(actionService.delete(id));
    }
}
