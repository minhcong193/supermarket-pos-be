package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.dto.request.PurchaseReceiptRequest;
import minhtc.vn.supermarketposbackend.dto.request.ReasonRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.dto.response.PurchaseReceiptResponse;
import minhtc.vn.supermarketposbackend.service.PurchaseReceiptService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/purchases")
@RequiredArgsConstructor
public class PurchaseReceiptController extends BaseController {

    private final PurchaseReceiptService purchaseReceiptService;

    @PostMapping
    @PreAuthorize("hasAuthority('purchase.create')")
    public ResponseEntity<BaseResponse<PurchaseReceiptResponse>> create(
            @Valid @RequestBody PurchaseReceiptRequest request) {
        return success(purchaseReceiptService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('purchase.update')")
    public ResponseEntity<BaseResponse<PurchaseReceiptResponse>> updateDraft(
            @PathVariable Long id,
            @Valid @RequestBody PurchaseReceiptRequest request) {
        return success(purchaseReceiptService.updateDraft(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('purchase.update')")
    public ResponseEntity<BaseResponse<String>> deleteDraft(@PathVariable Long id) {
        purchaseReceiptService.deleteDraft(id);
        return success();
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAuthority('purchase.create')")
    public ResponseEntity<BaseResponse<PurchaseReceiptResponse>> complete(@PathVariable Long id) {
        return success(purchaseReceiptService.complete(id));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('purchase.delete')")
    public ResponseEntity<BaseResponse<PurchaseReceiptResponse>> cancel(
            @PathVariable Long id,
            @Valid @RequestBody ReasonRequest request) {
        return success(purchaseReceiptService.cancel(id, request));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('purchase.view')")
    public ResponseEntity<BaseResponse<List<PurchaseReceiptResponse>>> getAll() {
        return success(purchaseReceiptService.findAllInScope());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('purchase.view')")
    public ResponseEntity<BaseResponse<PurchaseReceiptResponse>> getById(@PathVariable Long id) {
        return success(purchaseReceiptService.findById(id));
    }
}