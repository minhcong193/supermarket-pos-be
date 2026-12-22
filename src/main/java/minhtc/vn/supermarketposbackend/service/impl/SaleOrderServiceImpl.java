package minhtc.vn.supermarketposbackend.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.ReasonRequest;
import minhtc.vn.supermarketposbackend.dto.request.SaleOrderCreateRequest;
import minhtc.vn.supermarketposbackend.dto.response.SaleOrderResponse;
import minhtc.vn.supermarketposbackend.dto.response.StoreConfigSnapshot;
import minhtc.vn.supermarketposbackend.entity.*;
import minhtc.vn.supermarketposbackend.enums.*;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.*;
import minhtc.vn.supermarketposbackend.util.OrderPricingEngine;
import minhtc.vn.supermarketposbackend.util.SecurityContextUtils;
import minhtc.vn.supermarketposbackend.util.StockFormatUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SaleOrderServiceImpl implements SaleOrderService {

    private final SaleOrderRepository saleOrderRepository;
    private final SaleOrderItemRepository saleOrderItemRepository;
    private final SaleOrderPaymentRepository saleOrderPaymentRepository;
    private final ProductRepository productRepository;
    private final ProductUnitRepository productUnitRepository;
    private final UnitRepository unitRepository;
    private final CustomerRepository customerRepository;
    private final StoreConfigService storeConfigService;
    private final BranchAccessService branchAccessService;
    private final WorkShiftService workShiftService;
    private final StockLedgerService stockLedgerService;
    private final DocumentSequenceService documentSequenceService;
    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    @Override
    public OrderPricingEngine.OrderCalculation previewPricing(SaleOrderCreateRequest request) {
        StoreConfig store = storeConfigService.getOrCreateEntity();
        List<ResolvedLine> resolved = resolveLines(request.items());
        return computePricing(resolved, request, store);
    }

    @Override
    @Transactional
    public SaleOrderResponse createOrder(SaleOrderCreateRequest request) {
        return idempotencyService.execute(
                request.idempotencyKey(),
                "POST:/api/v1/orders",
                SaleOrderResponse.class,
                () -> createOrderWithCredit(request, 0L, true)
        );
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = SaleOrder.class, resultId = "#result.id()")
    public SaleOrderResponse createOrderWithCredit(
            SaleOrderCreateRequest request,
            long returnCreditAmount,
            boolean updateShiftCash
    ) {
        Branch branch = branchAccessService.resolveAndVerifyBranchForRequest(request.branchId());
        WorkShift shift = workShiftService.requireOpenShift(branch.getId(), false);

        if (request.customerId() != null) {
            customerRepository.findById(request.customerId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_CUSTOMER_ID));
        }

        // R-GD-09: Kiểm tra thời điểm bán ngoại tuyến (giới hạn 24h trước thời điểm server nhận)
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime soldAt = now;
        boolean soldOffline = false;
        if (request.offlineSoldAt() != null) {
            if (request.offlineSoldAt().isBefore(now.minusHours(24)) || request.offlineSoldAt().isAfter(now.plusMinutes(5))) {
                throw new CommonException(CommonErrorCode.OFFLINE_TIME_EXCEEDED);
            }
            soldAt = request.offlineSoldAt();
            soldOffline = true;
        }

        StoreConfig store = storeConfigService.getOrCreateEntity();
        List<ResolvedLine> resolvedLines = resolveLines(request.items());
        OrderPricingEngine.OrderCalculation calc = computePricing(resolvedLines, request, store);

        // Đối chiếu giá client gửi lên (Mục 7 & 12: PRICE_MISMATCH)
        if (request.clientExpectedTotal() != null && !request.clientExpectedTotal().equals(calc.totalPayable())) {
            throw CommonException.withDetails(
                    CommonErrorCode.PRICE_MISMATCH,
                    Map.of("server_total", calc.totalPayable())
            );
        }

        // Kiểm tra thanh toán (Mục 7.5): không ghi nợ, chỉ tiền mặt được trả thừa
        long amountDueAfterCredit = Math.max(0L, calc.totalPayable() - Math.max(0L, returnCreditAmount));
        List<SaleOrderCreateRequest.PaymentRequest> paymentReqs =
                request.payments() != null ? request.payments() : List.of();

        long cashPaid = 0L;
        long nonCashPaid = 0L;
        for (SaleOrderCreateRequest.PaymentRequest p : paymentReqs) {
            if (p.method() == PaymentMethod.CASH) {
                cashPaid += p.amount();
            } else {
                nonCashPaid += p.amount();
            }
        }
        long totalPaid = cashPaid + nonCashPaid;

        if (totalPaid < amountDueAfterCredit) {
            long missing = amountDueAfterCredit - totalPaid;
            throw CommonException.withDetails(
                    CommonErrorCode.PAYMENT_INSUFFICIENT,
                    Map.of("missing", missing),
                    missing
            );
        }
        if (nonCashPaid > amountDueAfterCredit) {
            throw new CommonException(CommonErrorCode.CASH_OVERPAY_ONLY_FOR_CASH);
        }

        long remainingForCash = Math.max(0L, amountDueAfterCredit - nonCashPaid);
        long changeAmount = Math.max(0L, cashPaid - remainingForCash);
        long cashNetReceived = cashPaid - changeAmount;

        // R-GD-02: Khóa dòng tồn theo thứ tự product_id tăng dần & kiểm tra tồn khả dụng
        List<Long> trackedProductIds = resolvedLines.stream()
                .filter(l -> Boolean.TRUE.equals(l.product().getTrackInventory()))
                .map(l -> l.product().getId())
                .distinct()
                .sorted()
                .toList();

        stockLedgerService.lockBranchInventories(branch.getId(), trackedProductIds);

        boolean allowNegativeStock = Boolean.TRUE.equals(store.getAllowNegativeStock());
        if (!allowNegativeStock && !trackedProductIds.isEmpty()) {
            Map<Long, BigDecimal> requiredByProduct = new LinkedHashMap<>();
            Map<Long, String> nameByProduct = new HashMap<>();
            for (ResolvedLine line : resolvedLines) {
                if (Boolean.TRUE.equals(line.product().getTrackInventory())) {
                    requiredByProduct.merge(line.product().getId(), line.baseQuantity(), BigDecimal::add);
                    nameByProduct.put(line.product().getId(), line.product().getName());
                }
            }

            List<Map<String, Object>> insufficientItems = new ArrayList<>();
            for (Map.Entry<Long, BigDecimal> entry : requiredByProduct.entrySet()) {
                BigDecimal available = stockLedgerService.getAvailableQuantity(branch.getId(), entry.getKey());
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
                String msg = "Tồn của " + first.get("product_name") + " chỉ còn "
                        + StockFormatUtils.formatQuantity((BigDecimal) first.get("available"))
                        + ". Sửa số lượng rồi thanh toán lại.";
                throw CommonException.withDetails(
                        CommonErrorCode.INSUFFICIENT_STOCK,
                        Map.of("items", insufficientItems),
                        msg
                );
            }
        }

        // R-GD-06: Cấp mã hóa đơn HDxxxxxx theo chi nhánh & chụp ảnh cấu hình cửa hàng
        String orderCode = documentSequenceService.nextCode(branch.getId(), DocumentType.ORDER);
        String snapshotJson = serializeStoreSnapshot();

        SaleOrder order = saleOrderRepository.save(SaleOrder.builder()
                .code(orderCode)
                .branchId(branch.getId())
                .shiftId(shift != null ? shift.getId() : null)
                .customerId(request.customerId())
                .status(SaleOrderStatus.COMPLETED)
                .subtotal(calc.subtotal())
                .orderDiscountType(request.orderDiscountType())
                .orderDiscountValue(request.orderDiscountValue() != null ? request.orderDiscountValue() : 0L)
                .orderDiscountAmount(calc.orderDiscountAmount())
                .vatMode(store.getVatMode())
                .totalTax(calc.totalTax())
                .totalBeforeRounding(calc.totalBeforeRounding())
                .roundingUnit(calc.roundingUnit())
                .roundingAmount(calc.roundingAmount())
                .roundingLabel(calc.roundingLabel())
                .totalPayable(calc.totalPayable())
                .totalPaid(totalPaid)
                .changeAmount(changeAmount)
                .cashNetReceived(cashNetReceived)
                .totalRefunded(0L)
                .storeConfigSnapshot(snapshotJson)
                .offlineSoldAt(request.offlineSoldAt())
                .soldOffline(soldOffline)
                .soldAt(soldAt)
                .note(request.note())
                .build());

        // Lưu dòng đơn + ghi thẻ kho (xuất kho, không đổi giá vốn)
        List<SaleOrderItem> savedItems = new ArrayList<>(resolvedLines.size());
        for (int i = 0; i < resolvedLines.size(); i++) {
            ResolvedLine line = resolvedLines.get(i);
            OrderPricingEngine.LineCalculation lc = calc.lines().get(i);
            long baseCostAtSale = stockLedgerService.getCurrentAverageCost(line.product().getId());

            SaleOrderItem savedItem = saleOrderItemRepository.save(SaleOrderItem.builder()
                    .orderId(order.getId())
                    .productId(line.product().getId())
                    .productUnitId(line.productUnit().getId())
                    .productName(line.product().getName())
                    .productSku(line.product().getSku())
                    .unitName(line.unitName())
                    .conversionRate(line.productUnit().getConversionRate())
                    .quantity(line.quantity())
                    .baseQuantity(line.baseQuantity())
                    .returnedQuantity(BigDecimal.ZERO)
                    .refundedAmount(0L)
                    .unitPrice(line.unitPrice())
                    .priceOverridden(line.priceOverridden())
                    .lineGross(lc.lineGross())
                    .discountType(line.discountType())
                    .discountValue(line.discountValue())
                    .lineDiscountAmount(lc.lineDiscountAmount())
                    .lineNetBeforeOrderDiscount(lc.lineNetBeforeOrderDiscount())
                    .allocatedOrderDiscount(lc.allocatedOrderDiscount())
                    .lineAfterAllocation(lc.lineAfterAllocation())
                    .taxRate(lc.taxRate())
                    .taxAmount(lc.taxAmount())
                    .lineRefundableTotal(lc.lineRefundableTotal())
                    .baseUnitCost(baseCostAtSale)
                    .invoiceLineLabel(StockFormatUtils.formatInvoiceLine(line.quantity(), line.unitName(), line.unitPrice()))
                    .build());
            savedItems.add(savedItem);

            if (Boolean.TRUE.equals(line.product().getTrackInventory())) {
                stockLedgerService.recordOutbound(
                        branch.getId(),
                        line.product().getId(),
                        line.productUnit().getId(),
                        line.quantity(),
                        line.productUnit().getConversionRate(),
                        line.baseQuantity(),
                        MovementType.SALE_OUT,
                        MovementReferenceType.SALE_ORDER,
                        orderCode,
                        "Chốt đơn " + orderCode + ": " + savedItem.getInvoiceLineLabel()
                );
            }
        }

        List<SaleOrderPayment> savedPayments = new ArrayList<>(paymentReqs.size());
        for (SaleOrderCreateRequest.PaymentRequest p : paymentReqs) {
            savedPayments.add(saleOrderPaymentRepository.save(SaleOrderPayment.builder()
                    .orderId(order.getId())
                    .method(p.method())
                    .amount(p.amount())
                    .reference(p.reference())
                    .build()));
        }

        if (updateShiftCash && shift != null && cashNetReceived > 0) {
            workShiftService.recordCashSale(shift.getId(), cashNetReceived);
        }

        return toResponse(order, savedItems, savedPayments);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = SaleOrder.class, id = "#orderId", reason = "#request.reason()")
    public SaleOrderResponse cancelOrder(Long orderId, ReasonRequest request) {
        if (request == null || request.reason() == null || request.reason().isBlank()) {
            throw new CommonException(CommonErrorCode.REASON_REQUIRED);
        }

        SaleOrder order = saleOrderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));

        branchAccessService.assertRecordBranchAccessibleOrNotFound(order.getBranchId());

        if (order.getStatus() == SaleOrderStatus.PARTIALLY_RETURNED
                || order.getStatus() == SaleOrderStatus.FULLY_RETURNED) {
            throw new CommonException(CommonErrorCode.ORDER_NOT_CANCELLABLE);
        }
        if (order.getStatus() != SaleOrderStatus.COMPLETED) {
            throw CommonException.withDetails(
                    CommonErrorCode.INVALID_STATE,
                    Map.of("state", order.getStatus().name())
            );
        }

        WorkShift cancelShift = null;
        if (order.getCashNetReceived() != null && order.getCashNetReceived() > 0) {
            cancelShift = workShiftService.requireOpenShift(order.getBranchId(), true);
        }

        List<SaleOrderItem> items = saleOrderItemRepository.findAllByOrderIdOrderByIdAsc(order.getId());
        List<Long> productIds = items.stream().map(SaleOrderItem::getProductId).distinct().sorted().toList();
        stockLedgerService.lockBranchInventories(order.getBranchId(), productIds);

        for (SaleOrderItem item : items) {
            Product product = productRepository.findById(item.getProductId()).orElse(null);
            if (product != null && Boolean.TRUE.equals(product.getTrackInventory())) {
                BigDecimal baseCost = BigDecimal.valueOf(item.getBaseUnitCost());
                BigDecimal unitCost = baseCost.multiply(BigDecimal.valueOf(item.getConversionRate()));
                stockLedgerService.recordInboundWithCostRecalc(
                        order.getBranchId(),
                        item.getProductId(),
                        item.getProductUnitId(),
                        item.getQuantity(),
                        item.getConversionRate(),
                        item.getBaseQuantity(),
                        unitCost,
                        baseCost,
                        MovementType.SALE_CANCEL_IN,
                        MovementReferenceType.SALE_ORDER,
                        order.getCode(),
                        "Hủy đơn " + order.getCode() + ": " + request.reason().trim()
                );
            }
        }

        if (cancelShift != null && order.getCashNetReceived() > 0) {
            workShiftService.recordCashRefund(cancelShift.getId(), order.getCashNetReceived());
        }

        order.setStatus(SaleOrderStatus.CANCELLED);
        order.setCancelReason(request.reason().trim());
        order.setCancelledAt(LocalDateTime.now());
        order.setCancelledBy(branchAccessService.getCurrentUsername());
        order.setTotalRefunded(order.getTotalPayable());
        SaleOrder saved = saleOrderRepository.save(order);

        List<SaleOrderPayment> payments = saleOrderPaymentRepository.findAllByOrderIdOrderByIdAsc(order.getId());
        return toResponse(saved, items, payments);
    }

    @Override
    public SaleOrderResponse findById(Long id) {
        SaleOrder order = saleOrderRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(order.getBranchId());
        return toResponse(order);
    }

    @Override
    public SaleOrderResponse findByCode(String code) {
        SaleOrder order = saleOrderRepository.findByCodeIgnoreCase(code.trim())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(order.getBranchId());
        return toResponse(order);
    }

    @Override
    public List<SaleOrderResponse> findAllInScope() {
        Set<Long> branchIds = branchAccessService.getAccessibleBranchIds();
        if (branchIds.isEmpty()) {
            return List.of();
        }
        return saleOrderRepository.findAllByBranchIdInOrderBySoldAtDesc(branchIds).stream()
                .map(this::toResponse)
                .toList();
    }

    private List<ResolvedLine> resolveLines(List<SaleOrderCreateRequest.ItemRequest> itemReqs) {
        List<ResolvedLine> resolved = new ArrayList<>(itemReqs.size());
        for (SaleOrderCreateRequest.ItemRequest req : itemReqs) {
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
            if (pu.getConversionRate() == 1
                    && !Boolean.TRUE.equals(product.getAllowFractionalSale())
                    && !StockFormatUtils.isWholeNumber(req.quantity())) {
                throw new CommonException(CommonErrorCode.QUANTITY_MUST_BE_INTEGER);
            }

            long unitPrice = pu.getSalePrice();
            boolean priceOverridden = false;
            if (req.overrideUnitPrice() != null && !req.overrideUnitPrice().equals(pu.getSalePrice())) {
                if (!SecurityContextUtils.hasAuthority("order.update")) {
                    throw new CommonException(CommonErrorCode.ORDER_PRICE_OVERRIDE_FORBIDDEN);
                }
                unitPrice = req.overrideUnitPrice();
                priceOverridden = true;
            }

            String unitName = unitRepository.findById(pu.getUnitId()).map(Unit::getName).orElse("");
            BigDecimal baseQty = req.quantity().multiply(BigDecimal.valueOf(pu.getConversionRate()));

            resolved.add(new ResolvedLine(
                    product,
                    pu,
                    unitName,
                    req.quantity(),
                    baseQty,
                    unitPrice,
                    priceOverridden,
                    req.discountType(),
                    req.discountValue() != null ? req.discountValue() : 0L,
                    req.taxRate() != null ? req.taxRate() : 0
            ));
        }
        return resolved;
    }

    private OrderPricingEngine.OrderCalculation computePricing(
            List<ResolvedLine> resolvedLines,
            SaleOrderCreateRequest request,
            StoreConfig store
    ) {
        List<OrderPricingEngine.LineInput> inputs = resolvedLines.stream()
                .map(l -> new OrderPricingEngine.LineInput(
                        l.quantity(),
                        l.unitPrice(),
                        l.discountType(),
                        l.discountValue(),
                        l.taxRate()
                ))
                .toList();

        return OrderPricingEngine.calculate(
                inputs,
                request.orderDiscountType(),
                request.orderDiscountValue() != null ? request.orderDiscountValue() : 0L,
                store.getVatMode(),
                store.getRoundingUnit() != null ? store.getRoundingUnit() : 0
        );
    }

    private String serializeStoreSnapshot() {
        try {
            StoreConfigSnapshot snapshot = storeConfigService.getPosConfigSnapshot();
            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception e) {
            return null;
        }
    }

    private SaleOrderResponse toResponse(SaleOrder order) {
        List<SaleOrderItem> items = saleOrderItemRepository.findAllByOrderIdOrderByIdAsc(order.getId());
        List<SaleOrderPayment> payments = saleOrderPaymentRepository.findAllByOrderIdOrderByIdAsc(order.getId());
        return toResponse(order, items, payments);
    }

    private SaleOrderResponse toResponse(
            SaleOrder order,
            List<SaleOrderItem> items,
            List<SaleOrderPayment> payments
    ) {
        boolean canViewCost = branchAccessService.canViewCost();
        List<SaleOrderResponse.ItemResponse> itemDtos = items.stream()
                .map(i -> new SaleOrderResponse.ItemResponse(
                        i.getId(),
                        i.getProductId(),
                        i.getProductUnitId(),
                        i.getProductName(),
                        i.getProductSku(),
                        i.getUnitName(),
                        i.getConversionRate(),
                        i.getQuantity(),
                        i.getBaseQuantity(),
                        i.getReturnedQuantity(),
                        i.getRefundedAmount(),
                        i.getUnitPrice(),
                        i.getPriceOverridden(),
                        i.getLineGross(),
                        i.getDiscountType(),
                        i.getDiscountValue(),
                        i.getLineDiscountAmount(),
                        i.getLineNetBeforeOrderDiscount(),
                        i.getAllocatedOrderDiscount(),
                        i.getLineAfterAllocation(),
                        i.getTaxRate(),
                        i.getTaxAmount(),
                        i.getLineRefundableTotal(),
                        canViewCost ? i.getBaseUnitCost() : null,
                        i.getInvoiceLineLabel()
                ))
                .toList();

        List<SaleOrderResponse.PaymentResponse> paymentDtos = payments.stream()
                .map(p -> new SaleOrderResponse.PaymentResponse(p.getId(), p.getMethod(), p.getAmount(), p.getReference()))
                .toList();

        return new SaleOrderResponse(
                order.getId(),
                order.getCode(),
                order.getBranchId(),
                order.getShiftId(),
                order.getCustomerId(),
                order.getStatus(),
                order.getSubtotal(),
                order.getOrderDiscountType(),
                order.getOrderDiscountValue(),
                order.getOrderDiscountAmount(),
                order.getVatMode(),
                order.getTotalTax(),
                order.getTotalBeforeRounding(),
                order.getRoundingUnit(),
                order.getRoundingAmount(),
                order.getRoundingLabel(),
                order.getTotalPayable(),
                order.getTotalPaid(),
                order.getChangeAmount(),
                order.getCashNetReceived(),
                order.getTotalRefunded(),
                order.getStoreConfigSnapshot(),
                order.getSoldOffline(),
                order.getSoldAt(),
                order.getCancelReason(),
                order.getCancelledAt(),
                order.getCancelledBy(),
                order.getNote(),
                order.getCreatedBy(),
                order.getVersion(),
                itemDtos,
                paymentDtos
        );
    }

    private record ResolvedLine(
            Product product,
            ProductUnit productUnit,
            String unitName,
            BigDecimal quantity,
            BigDecimal baseQuantity,
            long unitPrice,
            boolean priceOverridden,
            DiscountType discountType,
            long discountValue,
            int taxRate
    ) {
    }
}
