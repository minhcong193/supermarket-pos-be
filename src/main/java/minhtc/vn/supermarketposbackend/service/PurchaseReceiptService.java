package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.PurchaseReceiptRequest;
import minhtc.vn.supermarketposbackend.dto.request.ReasonRequest;
import minhtc.vn.supermarketposbackend.dto.response.PurchaseReceiptResponse;

import java.util.List;

public interface PurchaseReceiptService {

    PurchaseReceiptResponse create(PurchaseReceiptRequest request);

    PurchaseReceiptResponse updateDraft(Long id, PurchaseReceiptRequest request);

    void deleteDraft(Long id);

    PurchaseReceiptResponse complete(Long id);

    PurchaseReceiptResponse cancel(Long id, ReasonRequest request);

    PurchaseReceiptResponse findById(Long id);

    List<PurchaseReceiptResponse> findAllInScope();
}