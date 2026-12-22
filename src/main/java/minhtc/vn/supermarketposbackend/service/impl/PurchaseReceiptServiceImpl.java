package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.PurchaseReceiptRequest;
import minhtc.vn.supermarketposbackend.dto.request.ReasonRequest;
import minhtc.vn.supermarketposbackend.dto.response.PurchaseReceiptResponse;
import minhtc.vn.supermarketposbackend.entity.*;
import minhtc.vn.supermarketposbackend.enums.*;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.*;
import minhtc.vn.supermarketposbackend.util.OrderPricingEngine;
import minhtc.vn.supermarketposbackend.util.StockFormatUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PurchaseReceiptServiceImpl implements PurchaseReceiptService {

    private final PurchaseReceiptRepository purchaseReceiptRepository;
    private final PurchaseReceiptItemRepository purchaseReceiptItemRepository;
    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;
    private final ProductUnitRepository productUnitRepository;
    private final UnitRepository unitRepository;
    private final BranchAccessService branchAccessService;
    private final StockLedgerService stockLedgerService;
    private final DocumentSequenceService documentSequenceService;
    private final IdempotencyService idempotencyService;

    @Override
    @Transactional
    public PurchaseReceiptResponse create(PurchaseReceiptRequest request) {
        return idempotencyService.execute(
                request.idempotencyKey(),
                "POST:/api/v1/purchases",
                PurchaseReceiptResponse.class,
                () -> createInternal(request)
        );
    }

    @Audited(action = AuditAction.CREATE, entityClass = PurchaseReceipt.class, resultId = "#result.id()")
    protected PurchaseReceiptResponse createInternal(PurchaseReceiptRequest request) {
        Branch branch = branchAccessService.resolveAndVerifyBranchForRequest(request.branchId());
        Supplier supplier = supplierRepository.findById(request.supplierId())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_SUPPLIER_ID));

        if (request.items() == null || request.items().isEmpty()) {
            throw new CommonException(CommonErrorCode.PURCHASE_ITEMS_REQUIRED);
        }

        ComputedPurchase computed = computePurchase(request);
        String code = documentSequenceService.nextCode(branch.getId(), DocumentType.PURCHASE);

        PurchaseReceipt receipt = purchaseReceiptRepository.save(PurchaseReceipt.builder()
                .code(code)
                .branchId(branch.getId())
                .supplierId(supplier.getId())
                .status(PurchaseReceiptStatus.DRAFT)
                .subtotal(computed.subtotal())
                .discountType(request.discountType())
                .discountValue(request.discountValue() != null ? request.discountValue() : 0L)
                .discountAmount(computed.receiptDiscountAmount())
                .totalAmount(computed.totalAmount())
                .note(request.note())
                .build());

        List<PurchaseReceiptItem> savedItems = saveItems(receipt.getId(), computed.lines());

        if (Boolean.TRUE.equals(request.completeImmediately())) {
            return completeReceiptEntity(receipt, savedItems, supplier.getName());
        }

        return toResponse(receipt, supplier.getName(), savedItems);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = PurchaseReceipt.class, id = "#id")
    public PurchaseReceiptResponse updateDraft(Long id, PurchaseReceiptRequest request) {
        PurchaseReceipt receipt = purchaseReceiptRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));

        branchAccessService.assertRecordBranchAccessibleOrNotFound(receipt.getBranchId());
        if (receipt.getStatus() != PurchaseReceiptStatus.DRAFT) {
            throw CommonException.withDetails(
                    CommonErrorCode.INVALID_STATE,
                    Map.of("state", receipt.getStatus().name())
            );
        }
        if (request.version() != null && !request.version().equals(receipt.getVersion())) {
            throw new CommonException(CommonErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        }

        Supplier supplier = supplierRepository.findById(request.supplierId())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_SUPPLIER_ID));

        ComputedPurchase computed = computePurchase(request);
        receipt.setSupplierId(supplier.getId());
        receipt.setSubtotal(computed.subtotal());
        receipt.setDiscountType(request.discountType());
        receipt.setDiscountValue(request.discountValue() != null ? request.discountValue() : 0L);
        receipt.setDiscountAmount(computed.receiptDiscountAmount());
        receipt.setTotalAmount(computed.totalAmount());
        receipt.setNote(request.note());
        PurchaseReceipt saved = purchaseReceiptRepository.save(receipt);

        purchaseReceiptItemRepository.deleteAllByReceiptId(id);
        List<PurchaseReceiptItem> savedItems = saveItems(id, computed.lines());

        return toResponse(saved, supplier.getName(), savedItems);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = PurchaseReceipt.class, id = "#id")
    public void deleteDraft(Long id) {
        PurchaseReceipt receipt = purchaseReceiptRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(receipt.getBranchId());
        if (receipt.getStatus() != PurchaseReceiptStatus.DRAFT) {
            throw CommonException.withDetails(
                    CommonErrorCode.INVALID_STATE,
                    Map.of("state", receipt.getStatus().name())
            );
        }
        purchaseReceiptItemRepository.deleteAllByReceiptId(id);
        purchaseReceiptRepository.delete(receipt);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = PurchaseReceipt.class, id = "#id")
    public PurchaseReceiptResponse complete(Long id) {
        PurchaseReceipt receipt = purchaseReceiptRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(receipt.getBranchId());
        if (receipt.getStatus() != PurchaseReceiptStatus.DRAFT) {
            throw CommonException.withDetails(
                    CommonErrorCode.INVALID_STATE,
                    Map.of("state", receipt.getStatus().name())
            );
        }

        Supplier supplier = supplierRepository.findById(receipt.getSupplierId())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_SUPPLIER_ID));
        List<PurchaseReceiptItem> items = purchaseReceiptItemRepository.findAllByReceiptIdOrderByIdAsc(id);
        if (items.isEmpty()) {
            throw new CommonException(CommonErrorCode.PURCHASE_ITEMS_REQUIRED);
        }

        return completeReceiptEntity(receipt, items, supplier.getName());
    }

    /**
     * Mục 8.4 & 9: Admin hủy phiếu nhập đã hoàn tất (bắt buộc lý do, đủ tồn khả dụng, tính ngược giá vốn).
     */
    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = PurchaseReceipt.class, id = "#id", reason = "#request.reason()")
    public PurchaseReceiptResponse cancel(Long id, ReasonRequest request) {
        if (request == null || request.reason() == null || request.reason().isBlank()) {
            throw new CommonException(CommonErrorCode.REASON_REQUIRED);
        }

        PurchaseReceipt receipt = purchaseReceiptRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(receipt.getBranchId());

        if (receipt.getStatus() != PurchaseReceiptStatus.COMPLETED) {
            throw CommonException.withDetails(
                    CommonErrorCode.INVALID_STATE,
                    Map.of("state", receipt.getStatus().name())
            );
        }

        List<PurchaseReceiptItem> items = purchaseReceiptItemRepository.findAllByReceiptIdOrderByIdAsc(id);
        List<Long> productIds = items.stream().map(PurchaseReceiptItem::getProductId).distinct().sorted().toList();
        stockLedgerService.lockBranchInventories(receipt.getBranchId(), productIds);

        // Kiểm tra tồn khả dụng của kho phải >= tổng số lượng phiếu nhập cho từng sản phẩm (Mục 8.4)
        Map<Long, BigDecimal> requiredByProduct = new LinkedHashMap<>();
        Map<Long, String> nameByProduct = new HashMap<>();
        for (PurchaseReceiptItem item : items) {
            requiredByProduct.merge(item.getProductId(), item.getBaseQuantity(), BigDecimal::add);
            nameByProduct.put(item.getProductId(), item.getProductName());
        }

        List<Map<String, Object>> blockedItems = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> entry : requiredByProduct.entrySet()) {
            BigDecimal available = stockLedgerService.getAvailableQuantity(receipt.getBranchId(), entry.getKey());
            if (available.compareTo(entry.getValue()) < 0) {
                blockedItems.add(Map.of(
                        "product_id", entry.getKey(),
                        "product_name", nameByProduct.get(entry.getKey()),
                        "available", available,
                        "required", entry.getValue()
                ));
            }
        }
        if (!blockedItems.isEmpty()) {
            throw CommonException.withDetails(
                    CommonErrorCode.PURCHASE_CANCEL_BLOCKED,
                    Map.of("items", blockedItems)
            );
        }

        for (PurchaseReceiptItem item : items) {
            BigDecimal baseUnitCost = item.getEffectiveBaseUnitCost();
            BigDecimal unitCost = baseUnitCost.multiply(BigDecimal.valueOf(item.getConversionRate()));
            stockLedgerService.recordPurchaseCancelOutbound(
                    receipt.getBranchId(),
                    item.getProductId(),
                    item.getProductUnitId(),
                    item.getQuantity(),
                    item.getConversionRate(),
                    item.getBaseQuantity(),
                    unitCost,
                    baseUnitCost,
                    receipt.getCode(),
                    "Hủy phiếu nhập " + receipt.getCode() + ": " + request.reason().trim()
            );
        }

        receipt.setStatus(PurchaseReceiptStatus.CANCELLED);
        receipt.setCancelReason(request.reason().trim());
        receipt.setCancelledAt(LocalDateTime.now());
        receipt.setCancelledBy(branchAccessService.getCurrentUsername());
        PurchaseReceipt saved = purchaseReceiptRepository.save(receipt);

        String supplierName = supplierRepository.findById(saved.getSupplierId()).map(Supplier::getName).orElse(null);
        return toResponse(saved, supplierName, items);
    }

    @Override
    public PurchaseReceiptResponse findById(Long id) {
        PurchaseReceipt receipt = purchaseReceiptRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(receipt.getBranchId());
        String supplierName = supplierRepository.findById(receipt.getSupplierId()).map(Supplier::getName).orElse(null);
        List<PurchaseReceiptItem> items = purchaseReceiptItemRepository.findAllByReceiptIdOrderByIdAsc(id);
        return toResponse(receipt, supplierName, items);
    }

    @Override
    public List<PurchaseReceiptResponse> findAllInScope() {
        Set<Long> branchIds = branchAccessService.getAccessibleBranchIds();
        if (branchIds.isEmpty()) {
            return List.of();
        }
        return purchaseReceiptRepository.findAllByBranchIdInOrderByCreatedAtDesc(branchIds).stream()
                .map(r -> {
                    String supplierName = supplierRepository.findById(r.getSupplierId()).map(Supplier::getName).orElse(null);
                    return toResponse(r, supplierName, purchaseReceiptItemRepository.findAllByReceiptIdOrderByIdAsc(r.getId()));
                })
                .toList();
    }

    private PurchaseReceiptResponse completeReceiptEntity(
            PurchaseReceipt receipt,
            List<PurchaseReceiptItem> items,
            String supplierName
    ) {
        List<Long> productIds = items.stream().map(PurchaseReceiptItem::getProductId).distinct().sorted().toList();
        stockLedgerService.lockBranchInventories(receipt.getBranchId(), productIds);

        for (PurchaseReceiptItem item : items) {
            BigDecimal baseUnitCost = item.getEffectiveBaseUnitCost();
            BigDecimal unitCost = baseUnitCost.multiply(BigDecimal.valueOf(item.getConversionRate()));
            stockLedgerService.recordInboundWithCostRecalc(
                    receipt.getBranchId(),
                    item.getProductId(),
                    item.getProductUnitId(),
                    item.getQuantity(),
                    item.getConversionRate(),
                    item.getBaseQuantity(),
                    unitCost,
                    baseUnitCost,
                    MovementType.PURCHASE_IN,
                    MovementReferenceType.PURCHASE_RECEIPT,
                    receipt.getCode(),
                    "Nhập hàng " + receipt.getCode()
            );
        }

        receipt.setStatus(PurchaseReceiptStatus.COMPLETED);
        receipt.setCompletedAt(LocalDateTime.now());
        receipt.setCompletedBy(branchAccessService.getCurrentUsername());
        PurchaseReceipt saved = purchaseReceiptRepository.save(receipt);

        return toResponse(saved, supplierName, items);
    }

    private ComputedPurchase computePurchase(PurchaseReceiptRequest request) {
        List<Long> lineGrossList = new ArrayList<>(request.items().size());
        List<Long> lineDiscountList = new ArrayList<>(request.items().size());
        List<Long> lineAfterDiscList = new ArrayList<>(request.items().size());
        List<ResolvedPurchaseLine> resolved = new ArrayList<>(request.items().size());
        long subtotal = 0L;

        for (PurchaseReceiptRequest.ItemRequest req : request.items()) {
            Product product = productRepository.findById(req.productId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID));
            if (!Boolean.TRUE.equals(product.getActive())) {
                throw new CommonException(CommonErrorCode.PRODUCT_INACTIVE);
            }
            ProductUnit pu = productUnitRepository.findById(req.productUnitId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_UNIT_ID));
            if (!pu.getProductId().equals(product.getId())) {
                throw new CommonException(CommonErrorCode.PRODUCT_UNIT_NOT_BELONG_TO_PRODUCT);
            }
            if (!Boolean.TRUE.equals(pu.getActive())) {
                throw new CommonException(CommonErrorCode.PRODUCT_UNIT_INACTIVE);
            }
            if (pu.getConversionRate() > 1 && !StockFormatUtils.isWholeNumber(req.quantity())) {
                throw new CommonException(CommonErrorCode.QUANTITY_MUST_BE_INTEGER);
            }

            String unitName = unitRepository.findById(pu.getUnitId()).map(Unit::getName).orElse("");
            BigDecimal baseQty = req.quantity().multiply(BigDecimal.valueOf(pu.getConversionRate()));
            long gross = req.quantity().multiply(BigDecimal.valueOf(req.unitPrice()))
                    .setScale(0, RoundingMode.HALF_UP).longValueExact();
            long lineDisc = OrderPricingEngine.computeDiscount(
                    gross, req.discountType(), req.discountValue() != null ? req.discountValue() : 0L);
            long lineNetBeforeReceiptDisc = gross - lineDisc;

            lineGrossList.add(gross);
            lineDiscountList.add(lineDisc);
            lineAfterDiscList.add(lineNetBeforeReceiptDisc);
            subtotal += lineNetBeforeReceiptDisc;

            resolved.add(new ResolvedPurchaseLine(product, pu, unitName, req, baseQty));
        }

        long receiptDisc = OrderPricingEngine.computeDiscount(
                subtotal, request.discountType(), request.discountValue() != null ? request.discountValue() : 0L);
        List<Long> allocatedReceiptDiscs = OrderPricingEngine.allocateProportional(receiptDisc, lineAfterDiscList);

        List<ComputedLine> computedLines = new ArrayList<>(resolved.size());
        for (int i = 0; i < resolved.size(); i++) {
            ResolvedPurchaseLine r = resolved.get(i);
            long netAmount = lineAfterDiscList.get(i) - allocatedReceiptDiscs.get(i);
            // Mục 8.3: P vào quy về đơn vị cơ bản sau chiết khấu dòng và phân bổ chiết khấu phiếu
            BigDecimal effectiveBaseUnitCost = BigDecimal.valueOf(netAmount)
                    .divide(r.baseQty(), 4, RoundingMode.HALF_UP);

            computedLines.add(new ComputedLine(
                    r.product(), r.productUnit(), r.unitName(), r.req(), r.baseQty(),
                    lineGrossList.get(i), lineDiscountList.get(i), allocatedReceiptDiscs.get(i),
                    netAmount, effectiveBaseUnitCost
            ));
        }

        return new ComputedPurchase(subtotal, receiptDisc, subtotal - receiptDisc, computedLines);
    }

    private List<PurchaseReceiptItem> saveItems(Long receiptId, List<ComputedLine> lines) {
        List<PurchaseReceiptItem> saved = new ArrayList<>(lines.size());
        for (ComputedLine l : lines) {
            saved.add(purchaseReceiptItemRepository.save(PurchaseReceiptItem.builder()
                    .receiptId(receiptId)
                    .productId(l.product().getId())
                    .productUnitId(l.productUnit().getId())
                    .productName(l.product().getName())
                    .unitName(l.unitName())
                    .conversionRate(l.productUnit().getConversionRate())
                    .quantity(l.req().quantity())
                    .baseQuantity(l.baseQty())
                    .unitPrice(l.req().unitPrice())
                    .lineGross(l.lineGross())
                    .discountType(l.req().discountType())
                    .discountValue(l.req().discountValue() != null ? l.req().discountValue() : 0L)
                    .lineDiscountAmount(l.lineDisc())
                    .allocatedReceiptDiscount(l.allocatedReceiptDisc())
                    .lineNetAmount(l.netAmount())
                    .effectiveBaseUnitCost(l.effectiveBaseUnitCost())
                    .build()));
        }
        return saved;
    }

    private PurchaseReceiptResponse toResponse(
            PurchaseReceipt r,
            String supplierName,
            List<PurchaseReceiptItem> items
    ) {
        boolean canViewCost = branchAccessService.canViewCost();
        List<PurchaseReceiptResponse.ItemResponse> itemDtos = items.stream()
                .map(i -> new PurchaseReceiptResponse.ItemResponse(
                        i.getId(),
                        i.getProductId(),
                        i.getProductUnitId(),
                        i.getProductName(),
                        i.getUnitName(),
                        i.getConversionRate(),
                        i.getQuantity(),
                        i.getBaseQuantity(),
                        canViewCost ? i.getUnitPrice() : null,
                        canViewCost ? i.getLineGross() : null,
                        i.getDiscountType(),
                        canViewCost ? i.getDiscountValue() : null,
                        canViewCost ? i.getLineDiscountAmount() : null,
                        canViewCost ? i.getAllocatedReceiptDiscount() : null,
                        canViewCost ? i.getLineNetAmount() : null,
                        canViewCost ? i.getEffectiveBaseUnitCost() : null
                ))
                .toList();

        return new PurchaseReceiptResponse(
                r.getId(),
                r.getCode(),
                r.getBranchId(),
                r.getSupplierId(),
                supplierName,
                r.getStatus(),
                canViewCost ? r.getSubtotal() : null,
                r.getDiscountType(),
                canViewCost ? r.getDiscountValue() : null,
                canViewCost ? r.getDiscountAmount() : null,
                canViewCost ? r.getTotalAmount() : null,
                r.getNote(),
                r.getCompletedAt(),
                r.getCompletedBy(),
                r.getCancelReason(),
                r.getCancelledAt(),
                r.getCancelledBy(),
                r.getCreatedBy(),
                r.getVersion(),
                itemDtos
        );
    }

    private record ResolvedPurchaseLine(
            Product product,
            ProductUnit productUnit,
            String unitName,
            PurchaseReceiptRequest.ItemRequest req,
            BigDecimal baseQty
    ) {
    }

    private record ComputedLine(
            Product product,
            ProductUnit productUnit,
            String unitName,
            PurchaseReceiptRequest.ItemRequest req,
            BigDecimal baseQty,
            long lineGross,
            long lineDisc,
            long allocatedReceiptDisc,
            long netAmount,
            BigDecimal effectiveBaseUnitCost
    ) {
    }

    private record ComputedPurchase(
            long subtotal,
            long receiptDiscountAmount,
            long totalAmount,
            List<ComputedLine> lines
    ) {
    }
}
