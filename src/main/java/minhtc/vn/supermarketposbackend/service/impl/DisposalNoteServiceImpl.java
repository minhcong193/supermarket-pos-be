package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.DisposalNoteRequest;
import minhtc.vn.supermarketposbackend.dto.request.ReasonRequest;
import minhtc.vn.supermarketposbackend.dto.response.DisposalNoteResponse;
import minhtc.vn.supermarketposbackend.entity.*;
import minhtc.vn.supermarketposbackend.enums.*;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.*;
import minhtc.vn.supermarketposbackend.util.StockFormatUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DisposalNoteServiceImpl implements DisposalNoteService, DefectiveDisposalCreator {

    private final DisposalNoteRepository disposalNoteRepository;
    private final DisposalNoteItemRepository disposalNoteItemRepository;
    private final ProductRepository productRepository;
    private final ProductUnitRepository productUnitRepository;
    private final UnitRepository unitRepository;
    private final BranchAccessService branchAccessService;
    private final StockLedgerService stockLedgerService;
    private final DocumentSequenceService documentSequenceService;
    private final IdempotencyService idempotencyService;

    @Override
    @Transactional
    public DisposalNoteResponse create(DisposalNoteRequest request) {
        return idempotencyService.execute(
                request.idempotencyKey(),
                "POST:/api/v1/disposals",
                DisposalNoteResponse.class,
                () -> createInternal(request)
        );
    }

    @Audited(action = AuditAction.CREATE, entityClass = DisposalNote.class, resultId = "#result.id()")
    protected DisposalNoteResponse createInternal(DisposalNoteRequest request) {
        if (request.reason() == null || request.reason().isBlank()) {
            throw new CommonException(CommonErrorCode.DISPOSAL_REASON_REQUIRED);
        }
        Branch branch = branchAccessService.resolveAndVerifyBranchForRequest(request.branchId());
        String code = documentSequenceService.nextCode(branch.getId(), DocumentType.DISPOSAL);

        DisposalNote note = disposalNoteRepository.save(DisposalNote.builder()
                .code(code)
                .branchId(branch.getId())
                .status(DisposalNoteStatus.DRAFT)
                .reason(request.reason().trim())
                .build());

        List<DisposalNoteItem> items = saveItems(note.getId(), request.items());

        if (Boolean.TRUE.equals(request.submitImmediately())) {
            return submitEntity(note, items);
        }
        return toResponse(note, items);
    }

    /**
     * R-TH-07: Tự tạo kèm phiếu xuất hủy Chờ duyệt cho hàng lỗi trên phiếu trả hàng.
     */
    @Override
    @Transactional
    public Long createPendingDisposalFromReturn(
            Long branchId,
            Long returnOrderId,
            String returnCode,
            List<DefectiveItemInput> items
    ) {
        String code = documentSequenceService.nextCode(branchId, DocumentType.DISPOSAL);
        DisposalNote note = disposalNoteRepository.save(DisposalNote.builder()
                .code(code)
                .branchId(branchId)
                .status(DisposalNoteStatus.PENDING_APPROVAL)
                .reason("Hàng lỗi từ phiếu trả hàng " + returnCode)
                .sourceReturnId(returnOrderId)
                .build());

        for (DefectiveItemInput item : items) {
            disposalNoteItemRepository.save(DisposalNoteItem.builder()
                    .disposalNoteId(note.getId())
                    .productId(item.productId())
                    .productUnitId(item.productUnitId())
                    .productName(item.productName())
                    .unitName(item.unitName())
                    .conversionRate(item.conversionRate())
                    .quantity(item.quantity())
                    .baseQuantity(item.baseQuantity())
                    .build());
        }
        return note.getId();
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = DisposalNote.class, id = "#id")
    public DisposalNoteResponse updateDraft(Long id, DisposalNoteRequest request) {
        DisposalNote note = disposalNoteRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(note.getBranchId());

        if (note.getStatus() != DisposalNoteStatus.DRAFT) {
            throw CommonException.withDetails(
                    CommonErrorCode.INVALID_STATE,
                    Map.of("state", note.getStatus().name())
            );
        }
        if (request.version() != null && !request.version().equals(note.getVersion())) {
            throw new CommonException(CommonErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        }

        note.setReason(request.reason().trim());
        DisposalNote saved = disposalNoteRepository.save(note);

        disposalNoteItemRepository.deleteAllByDisposalNoteId(id);
        List<DisposalNoteItem> items = saveItems(id, request.items());
        return toResponse(saved, items);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = DisposalNote.class, id = "#id")
    public void deleteDraft(Long id) {
        DisposalNote note = disposalNoteRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(note.getBranchId());
        if (note.getStatus() != DisposalNoteStatus.DRAFT) {
            throw CommonException.withDetails(
                    CommonErrorCode.INVALID_STATE,
                    Map.of("state", note.getStatus().name())
            );
        }
        disposalNoteItemRepository.deleteAllByDisposalNoteId(id);
        disposalNoteRepository.delete(note);
    }

    /**
     * Mục 9: Nháp -> Chờ duyệt (kiểm tra đủ tồn khả dụng, giữ tồn!).
     */
    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = DisposalNote.class, id = "#id")
    public DisposalNoteResponse submitForApproval(Long id) {
        DisposalNote note = disposalNoteRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(note.getBranchId());

        if (note.getStatus() != DisposalNoteStatus.DRAFT) {
            throw CommonException.withDetails(
                    CommonErrorCode.INVALID_STATE,
                    Map.of("state", note.getStatus().name())
            );
        }
        List<DisposalNoteItem> items = disposalNoteItemRepository.findAllByDisposalNoteIdOrderByIdAsc(id);
        return submitEntity(note, items);
    }

    /**
     * Mục 9 & R-PQ-09: Chờ duyệt -> Đã duyệt (không tự duyệt; trừ tồn thực, bỏ giữ tồn, không đổi giá vốn).
     */
    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = DisposalNote.class, id = "#id")
    public DisposalNoteResponse approve(Long id) {
        DisposalNote note = disposalNoteRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(note.getBranchId());

        if (note.getStatus() != DisposalNoteStatus.PENDING_APPROVAL) {
            throw CommonException.withDetails(
                    CommonErrorCode.INVALID_STATE,
                    Map.of("state", note.getStatus().name())
            );
        }

        // R-PQ-09: Không tự duyệt phiếu do mình lập
        branchAccessService.assertNotSelfApproval(note.getCreatedBy());

        List<DisposalNoteItem> items = disposalNoteItemRepository.findAllByDisposalNoteIdOrderByIdAsc(id);
        List<Long> productIds = items.stream().map(DisposalNoteItem::getProductId).distinct().sorted().toList();
        stockLedgerService.lockBranchInventories(note.getBranchId(), productIds);

        for (DisposalNoteItem item : items) {
            long currentCost = stockLedgerService.getCurrentAverageCost(item.getProductId());
            item.setUnitCostAtApproval(currentCost);
            disposalNoteItemRepository.save(item);

            stockLedgerService.recordOutbound(
                    note.getBranchId(),
                    item.getProductId(),
                    item.getProductUnitId(),
                    item.getQuantity(),
                    item.getConversionRate(),
                    item.getBaseQuantity(),
                    MovementType.DAMAGE_OUT,
                    MovementReferenceType.DAMAGE_NOTE,
                    note.getCode(),
                    "Duyệt xuất hủy " + note.getCode() + ": " + note.getReason()
            );
        }

        note.setStatus(DisposalNoteStatus.APPROVED);
        note.setApprovedBy(branchAccessService.getCurrentUsername());
        note.setApprovedAt(LocalDateTime.now());
        DisposalNote saved = disposalNoteRepository.save(note);

        return toResponse(saved, items);
    }

    /**
     * Mục 9: Chờ duyệt -> Từ chối (bắt buộc lý do, bỏ giữ tồn).
     */
    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = DisposalNote.class, id = "#id", reason = "#request.reason()")
    public DisposalNoteResponse reject(Long id, ReasonRequest request) {
        if (request == null || request.reason() == null || request.reason().isBlank()) {
            throw new CommonException(CommonErrorCode.REASON_REQUIRED);
        }
        DisposalNote note = disposalNoteRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(note.getBranchId());

        if (note.getStatus() != DisposalNoteStatus.PENDING_APPROVAL) {
            throw CommonException.withDetails(
                    CommonErrorCode.INVALID_STATE,
                    Map.of("state", note.getStatus().name())
            );
        }

        note.setStatus(DisposalNoteStatus.REJECTED);
        note.setRejectReason(request.reason().trim());
        note.setRejectedBy(branchAccessService.getCurrentUsername());
        note.setRejectedAt(LocalDateTime.now());
        DisposalNote saved = disposalNoteRepository.save(note);

        List<DisposalNoteItem> items = disposalNoteItemRepository.findAllByDisposalNoteIdOrderByIdAsc(id);
        return toResponse(saved, items);
    }

    @Override
    public DisposalNoteResponse findById(Long id) {
        DisposalNote note = disposalNoteRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(note.getBranchId());
        return toResponse(note, disposalNoteItemRepository.findAllByDisposalNoteIdOrderByIdAsc(id));
    }

    @Override
    public List<DisposalNoteResponse> findAllInScope() {
        Set<Long> branchIds = branchAccessService.getAccessibleBranchIds();
        if (branchIds.isEmpty()) {
            return List.of();
        }
        return disposalNoteRepository.findAllByBranchIdInOrderByCreatedAtDesc(branchIds).stream()
                .map(n -> toResponse(n, disposalNoteItemRepository.findAllByDisposalNoteIdOrderByIdAsc(n.getId())))
                .toList();
    }

    private DisposalNoteResponse submitEntity(DisposalNote note, List<DisposalNoteItem> items) {
        if (note.getReason() == null || note.getReason().isBlank()) {
            throw new CommonException(CommonErrorCode.DISPOSAL_REASON_REQUIRED);
        }
        List<Long> productIds = items.stream().map(DisposalNoteItem::getProductId).distinct().sorted().toList();
        stockLedgerService.lockBranchInventories(note.getBranchId(), productIds);

        Map<Long, BigDecimal> requiredByProduct = new LinkedHashMap<>();
        Map<Long, String> nameByProduct = new HashMap<>();
        for (DisposalNoteItem item : items) {
            requiredByProduct.merge(item.getProductId(), item.getBaseQuantity(), BigDecimal::add);
            nameByProduct.put(item.getProductId(), item.getProductName());
        }

        List<Map<String, Object>> insufficientItems = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> entry : requiredByProduct.entrySet()) {
            BigDecimal available = stockLedgerService.getAvailableQuantity(note.getBranchId(), entry.getKey());
            if (available.compareTo(entry.getValue()) < 0) {
                insufficientItems.add(Map.of(
                        "product_id", entry.getKey(),
                        "product_name", nameByProduct.get(entry.getKey()),
                        "available", available,
                        "required", entry.getValue()
                ));
            }
        }
        if (!insufficientItems.isEmpty()) {
            Map<String, Object> first = insufficientItems.getFirst();
            String msg = "Tồn khả dụng của " + first.get("product_name") + " chỉ còn "
                    + StockFormatUtils.formatQuantity((BigDecimal) first.get("available")) + ".";
            throw CommonException.withDetails(
                    CommonErrorCode.INSUFFICIENT_STOCK,
                    Map.of("items", insufficientItems),
                    msg
            );
        }

        note.setStatus(DisposalNoteStatus.PENDING_APPROVAL);
        DisposalNote saved = disposalNoteRepository.save(note);
        return toResponse(saved, items);
    }

    private List<DisposalNoteItem> saveItems(Long disposalNoteId, List<DisposalNoteRequest.ItemRequest> reqItems) {
        List<DisposalNoteItem> saved = new ArrayList<>(reqItems.size());
        for (DisposalNoteRequest.ItemRequest req : reqItems) {
            Product product = productRepository.findById(req.productId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID));
            ProductUnit pu = productUnitRepository.findById(req.productUnitId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_UNIT_ID));
            if (!pu.getProductId().equals(product.getId())) {
                throw new CommonException(CommonErrorCode.PRODUCT_UNIT_NOT_BELONG_TO_PRODUCT);
            }
            if (pu.getConversionRate() > 1 && !StockFormatUtils.isWholeNumber(req.quantity())) {
                throw new CommonException(CommonErrorCode.QUANTITY_MUST_BE_INTEGER);
            }
            String unitName = unitRepository.findById(pu.getUnitId()).map(Unit::getName).orElse("");
            BigDecimal baseQty = req.quantity().multiply(BigDecimal.valueOf(pu.getConversionRate()));

            saved.add(disposalNoteItemRepository.save(DisposalNoteItem.builder()
                    .disposalNoteId(disposalNoteId)
                    .productId(product.getId())
                    .productUnitId(pu.getId())
                    .productName(product.getName())
                    .unitName(unitName)
                    .conversionRate(pu.getConversionRate())
                    .quantity(req.quantity())
                    .baseQuantity(baseQty)
                    .build()));
        }
        return saved;
    }

    private DisposalNoteResponse toResponse(DisposalNote n, List<DisposalNoteItem> items) {
        boolean canViewCost = branchAccessService.canViewCost();
        List<DisposalNoteResponse.ItemResponse> itemDtos = items.stream()
                .map(i -> new DisposalNoteResponse.ItemResponse(
                        i.getId(),
                        i.getProductId(),
                        i.getProductUnitId(),
                        i.getProductName(),
                        i.getUnitName(),
                        i.getConversionRate(),
                        i.getQuantity(),
                        i.getBaseQuantity(),
                        canViewCost ? i.getUnitCostAtApproval() : null
                ))
                .toList();

        return new DisposalNoteResponse(
                n.getId(),
                n.getCode(),
                n.getBranchId(),
                n.getStatus(),
                n.getReason(),
                n.getSourceReturnId(),
                n.getCreatedBy(),
                n.getApprovedBy(),
                n.getApprovedAt(),
                n.getRejectedBy(),
                n.getRejectedAt(),
                n.getRejectReason(),
                n.getVersion(),
                itemDtos
        );
    }
}
