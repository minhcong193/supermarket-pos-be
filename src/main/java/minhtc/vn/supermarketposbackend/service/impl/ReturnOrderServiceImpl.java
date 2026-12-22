package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.ExchangeOrderRequest;
import minhtc.vn.supermarketposbackend.dto.request.ReturnOrderCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.SaleOrderCreateRequest;
import minhtc.vn.supermarketposbackend.dto.response.ExchangeOrderResponse;
import minhtc.vn.supermarketposbackend.dto.response.ReturnOrderResponse;
import minhtc.vn.supermarketposbackend.dto.response.SaleOrderResponse;
import minhtc.vn.supermarketposbackend.entity.*;
import minhtc.vn.supermarketposbackend.enums.*;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReturnOrderServiceImpl implements ReturnOrderService {

    private final ReturnOrderRepository returnOrderRepository;
    private final ReturnOrderItemRepository returnOrderItemRepository;
    private final SaleOrderRepository saleOrderRepository;
    private final SaleOrderItemRepository saleOrderItemRepository;
    private final ProductRepository productRepository;
    private final BranchAccessService branchAccessService;
    private final WorkShiftService workShiftService;
    private final StockLedgerService stockLedgerService;
    private final DocumentSequenceService documentSequenceService;
    private final IdempotencyService idempotencyService;
    private final DefectiveDisposalCreator defectiveDisposalCreator;
    private final SaleOrderService saleOrderService;

    @Override
    @Transactional
    public ReturnOrderResponse createReturn(ReturnOrderCreateRequest request) {
        return idempotencyService.execute(
                request.idempotencyKey(),
                "POST:/api/v1/returns",
                ReturnOrderResponse.class,
                () -> processReturnInternal(request, true)
        );
    }

    @Override
    @Transactional
    public ExchangeOrderResponse exchange(ExchangeOrderRequest request) {
        return idempotencyService.execute(
                request.idempotencyKey(),
                "POST:/api/v1/returns/exchange",
                ExchangeOrderResponse.class,
                () -> processExchangeInternal(request)
        );
    }

    private ExchangeOrderResponse processExchangeInternal(ExchangeOrderRequest request) {
        ReturnOrderResponse returnResponse = processReturnInternal(request.returnPart(), false);

        SaleOrderCreateRequest newReq = new SaleOrderCreateRequest(
                returnResponse.branchId(),
                request.newOrderPart().customerId(),
                request.newOrderPart().items(),
                request.newOrderPart().orderDiscountType(),
                request.newOrderPart().orderDiscountValue(),
                request.newOrderPart().clientExpectedTotal(),
                request.additionalPayments() != null ? request.additionalPayments() : request.newOrderPart().payments(),
                null,
                request.newOrderPart().offlineSoldAt(),
                request.newOrderPart().note()
        );

        SaleOrderResponse newOrder = saleOrderService.createOrderWithCredit(
                newReq, returnResponse.totalRefund(), false);

        ReturnOrder returnEntity = returnOrderRepository.findById(returnResponse.id())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        returnEntity.setExchangeOrderId(newOrder.id());
        returnOrderRepository.save(returnEntity);

        long netDiff = newOrder.totalPayable() - returnResponse.totalRefund();
        long customerPaidExtra = Math.max(0L, netDiff);
        long storeCashRefunded = Math.max(0L, -netDiff);

        if (returnResponse.shiftId() != null) {
            if (newOrder.cashNetReceived() != null && newOrder.cashNetReceived() > 0) {
                workShiftService.recordCashSale(returnResponse.shiftId(), newOrder.cashNetReceived());
            }
            if (storeCashRefunded > 0) {
                workShiftService.recordCashRefund(returnResponse.shiftId(), storeCashRefunded);
            }
        }

        ReturnOrderResponse updatedReturn = new ReturnOrderResponse(
                returnResponse.id(),
                returnResponse.code(),
                returnResponse.branchId(),
                returnResponse.originalOrderId(),
                returnResponse.originalOrderCode(),
                returnResponse.shiftId(),
                newOrder.id(),
                returnResponse.autoDisposalNoteId(),
                returnResponse.itemsRefundTotal(),
                returnResponse.roundingRefundAmount(),
                returnResponse.totalRefund(),
                returnResponse.reason(),
                returnResponse.createdBy(),
                returnResponse.createdAt(),
                returnResponse.items()
        );

        return new ExchangeOrderResponse(
                updatedReturn,
                newOrder,
                netDiff,
                customerPaidExtra,
                storeCashRefunded
        );
    }

    @Audited(action = AuditAction.CREATE, entityClass = ReturnOrder.class, resultId = "#result.id()")
    protected ReturnOrderResponse processReturnInternal(ReturnOrderCreateRequest request, boolean deductCashFromShift) {
        SaleOrder originalOrder = resolveAndLockOriginalOrder(request);

        if (request.branchId() != null && !request.branchId().equals(originalOrder.getBranchId())) {
            throw CommonException.withDetails(
                    CommonErrorCode.ORDER_NOT_RETURNABLE,
                    Map.of("reason", "BRANCH_MISMATCH")
            );
        }
        branchAccessService.assertRecordBranchAccessibleOrNotFound(originalOrder.getBranchId());

        if (originalOrder.getStatus() != SaleOrderStatus.COMPLETED
                && originalOrder.getStatus() != SaleOrderStatus.PARTIALLY_RETURNED) {
            throw CommonException.withDetails(
                    CommonErrorCode.ORDER_NOT_RETURNABLE,
                    Map.of("reason", originalOrder.getStatus().name())
            );
        }

        WorkShift shift = workShiftService.requireOpenShift(originalOrder.getBranchId(), true);

        List<SaleOrderItem> originalItems = saleOrderItemRepository.findAllByOrderIdOrderByIdAsc(originalOrder.getId());
        Map<Long, SaleOrderItem> origItemMap = originalItems.stream()
                .collect(Collectors.toMap(SaleOrderItem::getId, Function.identity()));

        Map<Long, BigDecimal> requestedQtyByLine = new LinkedHashMap<>();
        for (ReturnOrderCreateRequest.ReturnItemRequest reqItem : request.items()) {
            SaleOrderItem origItem = origItemMap.get(reqItem.originalOrderItemId());
            if (origItem == null) {
                throw new CommonException(CommonErrorCode.NOT_FOUND);
            }
            requestedQtyByLine.merge(origItem.getId(), reqItem.quantity(), BigDecimal::add);
        }

        List<Map<String, Object>> exceededItems = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> entry : requestedQtyByLine.entrySet()) {
            SaleOrderItem origItem = origItemMap.get(entry.getKey());
            BigDecimal remaining = origItem.getQuantity().subtract(origItem.getReturnedQuantity());
            if (entry.getValue().compareTo(remaining) > 0) {
                exceededItems.add(Map.of(
                        "original_order_item_id", origItem.getId(),
                        "product_name", origItem.getProductName(),
                        "remaining_returnable", remaining,
                        "requested", entry.getValue()
                ));
            }
        }
        if (!exceededItems.isEmpty()) {
            Map<String, Object> first = exceededItems.getFirst();
            throw CommonException.withDetails(
                    CommonErrorCode.RETURN_QTY_EXCEEDS,
                    Map.of("items", exceededItems),
                    first.get("product_name"),
                    first.get("remaining_returnable")
            );
        }

        // R-TH-04 (AC-14): Lần trả cuối của dòng hoàn đúng phần còn lại chưa hoàn
        long itemsRefundTotal = 0L;
        List<ComputedReturnLine> computedLines = new ArrayList<>(request.items().size());

        for (ReturnOrderCreateRequest.ReturnItemRequest reqItem : request.items()) {
            SaleOrderItem origItem = origItemMap.get(reqItem.originalOrderItemId());
            BigDecimal newReturnedQty = origItem.getReturnedQuantity().add(reqItem.quantity());
            boolean isFinalForLine = newReturnedQty.compareTo(origItem.getQuantity()) == 0;

            long remainingRefundable = origItem.getLineRefundableTotal() - origItem.getRefundedAmount();
            long lineRefund;
            if (isFinalForLine) {
                lineRefund = remainingRefundable;
            } else {
                long prorated = BigDecimal.valueOf(origItem.getLineRefundableTotal())
                        .multiply(reqItem.quantity())
                        .divide(origItem.getQuantity(), 0, RoundingMode.HALF_UP)
                        .longValueExact();
                lineRefund = Math.min(prorated, remainingRefundable);
            }

            origItem.setReturnedQuantity(newReturnedQty);
            origItem.setRefundedAmount(origItem.getRefundedAmount() + lineRefund);
            saleOrderItemRepository.save(origItem);

            itemsRefundTotal += lineRefund;
            BigDecimal baseQty = reqItem.quantity().multiply(BigDecimal.valueOf(origItem.getConversionRate()));
            computedLines.add(new ComputedReturnLine(origItem, reqItem.quantity(), baseQty, lineRefund, Boolean.TRUE.equals(reqItem.defective())));
        }

        // R-TH-05 (AC-15): Phần làm tròn chỉ tính vào phiếu trả cuối cùng làm đơn trả hết
        boolean allLinesFullyReturned = originalItems.stream()
                .allMatch(i -> i.getReturnedQuantity().compareTo(i.getQuantity()) >= 0);

        long roundingRefund = allLinesFullyReturned ? originalOrder.getRoundingAmount() : 0L;
        long totalRefund = itemsRefundTotal + roundingRefund;

        String returnCode = documentSequenceService.nextCode(originalOrder.getBranchId(), DocumentType.RETURN);

        ReturnOrder returnOrder = returnOrderRepository.save(ReturnOrder.builder()
                .code(returnCode)
                .branchId(originalOrder.getBranchId())
                .originalOrderId(originalOrder.getId())
                .shiftId(shift != null ? shift.getId() : null)
                .itemsRefundTotal(itemsRefundTotal)
                .roundingRefundAmount(roundingRefund)
                .totalRefund(totalRefund)
                .reason(request.reason())
                .build());

        List<Long> productIds = computedLines.stream()
                .map(l -> l.origItem().getProductId())
                .distinct().sorted().toList();
        stockLedgerService.lockBranchInventories(originalOrder.getBranchId(), productIds);

        List<ReturnOrderItem> savedReturnItems = new ArrayList<>(computedLines.size());
        List<DefectiveDisposalCreator.DefectiveItemInput> defectiveItems = new ArrayList<>();

        for (ComputedReturnLine line : computedLines) {
            SaleOrderItem orig = line.origItem();
            ReturnOrderItem savedItem = returnOrderItemRepository.save(ReturnOrderItem.builder()
                    .returnOrderId(returnOrder.getId())
                    .originalOrderItemId(orig.getId())
                    .productId(orig.getProductId())
                    .productUnitId(orig.getProductUnitId())
                    .productName(orig.getProductName())
                    .unitName(orig.getUnitName())
                    .conversionRate(orig.getConversionRate())
                    .quantity(line.returnQty())
                    .baseQuantity(line.baseQty())
                    .refundAmount(line.refundAmount())
                    .baseUnitCost(orig.getBaseUnitCost())
                    .defective(line.defective())
                    .build());
            savedReturnItems.add(savedItem);

            Product product = productRepository.findById(orig.getProductId()).orElse(null);
            if (product != null && Boolean.TRUE.equals(product.getTrackInventory())) {
                BigDecimal baseCost = BigDecimal.valueOf(orig.getBaseUnitCost());
                BigDecimal unitCost = baseCost.multiply(BigDecimal.valueOf(orig.getConversionRate()));
                stockLedgerService.recordInboundWithCostRecalc(
                        originalOrder.getBranchId(),
                        orig.getProductId(),
                        orig.getProductUnitId(),
                        line.returnQty(),
                        orig.getConversionRate(),
                        line.baseQty(),
                        unitCost,
                        baseCost,
                        MovementType.SALE_RETURN_IN,
                        MovementReferenceType.SALE_RETURN,
                        returnCode,
                        "Trả hàng " + returnCode + " (đơn " + originalOrder.getCode() + ")"
                );
            }

            if (line.defective()) {
                defectiveItems.add(new DefectiveDisposalCreator.DefectiveItemInput(
                        orig.getProductId(),
                        orig.getProductUnitId(),
                        orig.getProductName(),
                        orig.getUnitName(),
                        orig.getConversionRate(),
                        line.returnQty(),
                        line.baseQty()
                ));
            }
        }

        if (!defectiveItems.isEmpty()) {
            Long disposalId = defectiveDisposalCreator.createPendingDisposalFromReturn(
                    originalOrder.getBranchId(), returnOrder.getId(), returnCode, defectiveItems);
            returnOrder.setAutoDisposalNoteId(disposalId);
            returnOrder = returnOrderRepository.save(returnOrder);
        }

        originalOrder.setStatus(allLinesFullyReturned
                ? SaleOrderStatus.FULLY_RETURNED
                : SaleOrderStatus.PARTIALLY_RETURNED);
        originalOrder.setTotalRefunded(originalOrder.getTotalRefunded() + totalRefund);
        saleOrderRepository.save(originalOrder);

        if (deductCashFromShift && shift != null && totalRefund > 0) {
            workShiftService.recordCashRefund(shift.getId(), totalRefund);
        }

        return toResponse(returnOrder, originalOrder.getCode(), savedReturnItems);
    }

    @Override
    public ReturnOrderResponse findById(Long id) {
        ReturnOrder ro = returnOrderRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(ro.getBranchId());
        String origCode = saleOrderRepository.findById(ro.getOriginalOrderId()).map(SaleOrder::getCode).orElse(null);
        List<ReturnOrderItem> items = returnOrderItemRepository.findAllByReturnOrderIdOrderByIdAsc(ro.getId());
        return toResponse(ro, origCode, items);
    }

    @Override
    public List<ReturnOrderResponse> findByOriginalOrderId(Long originalOrderId) {
        SaleOrder order = saleOrderRepository.findById(originalOrderId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(order.getBranchId());
        return returnOrderRepository.findAllByOriginalOrderIdOrderByCreatedAtDesc(originalOrderId).stream()
                .map(ro -> toResponse(ro, order.getCode(),
                        returnOrderItemRepository.findAllByReturnOrderIdOrderByIdAsc(ro.getId())))
                .toList();
    }

    @Override
    public List<ReturnOrderResponse> findAllInScope() {
        Set<Long> branchIds = branchAccessService.getAccessibleBranchIds();
        if (branchIds.isEmpty()) {
            return List.of();
        }
        return returnOrderRepository.findAllByBranchIdInOrderByCreatedAtDesc(branchIds).stream()
                .map(ro -> {
                    String origCode = saleOrderRepository.findById(ro.getOriginalOrderId()).map(SaleOrder::getCode).orElse(null);
                    return toResponse(ro, origCode, returnOrderItemRepository.findAllByReturnOrderIdOrderByIdAsc(ro.getId()));
                })
                .toList();
    }

    private SaleOrder resolveAndLockOriginalOrder(ReturnOrderCreateRequest request) {
        Long orderId = request.originalOrderId();
        if (orderId == null && request.originalOrderCode() != null && !request.originalOrderCode().isBlank()) {
            orderId = saleOrderRepository.findByCodeIgnoreCase(request.originalOrderCode().trim())
                    .map(SaleOrder::getId)
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        }
        if (orderId == null) {
            throw new CommonException(CommonErrorCode.NOT_FOUND);
        }
        return saleOrderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
    }

    private ReturnOrderResponse toResponse(ReturnOrder ro, String origOrderCode, List<ReturnOrderItem> items) {
        boolean canViewCost = branchAccessService.canViewCost();
        List<ReturnOrderResponse.ItemResponse> itemDtos = items.stream()
                .map(i -> new ReturnOrderResponse.ItemResponse(
                        i.getId(),
                        i.getOriginalOrderItemId(),
                        i.getProductId(),
                        i.getProductUnitId(),
                        i.getProductName(),
                        i.getUnitName(),
                        i.getConversionRate(),
                        i.getQuantity(),
                        i.getBaseQuantity(),
                        i.getRefundAmount(),
                        canViewCost ? i.getBaseUnitCost() : null,
                        i.getDefective()
                ))
                .toList();

        return new ReturnOrderResponse(
                ro.getId(),
                ro.getCode(),
                ro.getBranchId(),
                ro.getOriginalOrderId(),
                origOrderCode,
                ro.getShiftId(),
                ro.getExchangeOrderId(),
                ro.getAutoDisposalNoteId(),
                ro.getItemsRefundTotal(),
                ro.getRoundingRefundAmount(),
                ro.getTotalRefund(),
                ro.getReason(),
                ro.getCreatedBy(),
                ro.getCreatedAt(),
                itemDtos
        );
    }

    private record ComputedReturnLine(
            SaleOrderItem origItem,
            BigDecimal returnQty,
            BigDecimal baseQty,
            long refundAmount,
            boolean defective
    ) {
    }
}
