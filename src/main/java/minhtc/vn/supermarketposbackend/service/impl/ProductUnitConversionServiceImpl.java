package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.dto.request.OrderStockCheckRequest;
import minhtc.vn.supermarketposbackend.dto.request.PurchaseStockReceiveRequest;
import minhtc.vn.supermarketposbackend.dto.request.SaleStockDeductRequest;
import minhtc.vn.supermarketposbackend.dto.response.OrderStockCheckResponse;
import minhtc.vn.supermarketposbackend.dto.response.PurchaseStockReceiveResponse;
import minhtc.vn.supermarketposbackend.dto.response.SaleStockDeductResponse;
import minhtc.vn.supermarketposbackend.entity.*;
import minhtc.vn.supermarketposbackend.enums.MovementReferenceType;
import minhtc.vn.supermarketposbackend.enums.MovementType;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.BranchService;
import minhtc.vn.supermarketposbackend.service.ProductUnitConversionService;
import minhtc.vn.supermarketposbackend.service.StoreConfigService;
import minhtc.vn.supermarketposbackend.util.SecurityContextUtils;
import minhtc.vn.supermarketposbackend.util.StockFormatUtils;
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
public class ProductUnitConversionServiceImpl implements ProductUnitConversionService {

    private final ProductRepository productRepository;
    private final ProductUnitRepository productUnitRepository;
    private final UnitRepository unitRepository;
    private final ProductInventoryRepository productInventoryRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final BranchRepository branchRepository;
    private final BranchService branchService;
    private final StoreConfigService storeConfigService;

    @Override
    public OrderStockCheckResponse checkOrderStock(OrderStockCheckRequest request) {
        Branch branch = resolveBranch(request.branchId());
        boolean allowNegativeStock = Boolean.TRUE.equals(storeConfigService.getOrCreateEntity().getAllowNegativeStock());

        List<OrderStockCheckResponse.CheckedLine> checkedLines = new ArrayList<>();
        Map<Long, List<OrderStockCheckResponse.CheckedLine>> linesByProduct = new LinkedHashMap<>();
        Map<Long, Product> productCache = new HashMap<>();

        for (OrderStockCheckRequest.LineItem item : request.items()) {
            Product product = productCache.computeIfAbsent(item.productId(), id ->
                    productRepository.findById(id)
                            .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID)));
            if (!Boolean.TRUE.equals(product.getActive())) {
                throw new CommonException(CommonErrorCode.PRODUCT_INACTIVE);
            }

            ProductUnit pu = productUnitRepository.findById(item.productUnitId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_UNIT_ID));
            if (!pu.getProductId().equals(product.getId())) {
                throw new CommonException(CommonErrorCode.PRODUCT_UNIT_NOT_BELONG_TO_PRODUCT);
            }
            if (!Boolean.TRUE.equals(pu.getActive())) {
                throw new CommonException(CommonErrorCode.PRODUCT_UNIT_INACTIVE);
            }

            validateQuantityScale(product, pu, item.quantity());

            String unitName = unitRepository.findById(pu.getUnitId()).map(Unit::getName).orElse("");
            BigDecimal requiredBaseQty = item.quantity().multiply(BigDecimal.valueOf(pu.getConversionRate()));
            BigDecimal lineTotal = item.quantity().multiply(BigDecimal.valueOf(pu.getSalePrice()));
            String invoiceLabel = StockFormatUtils.formatInvoiceLine(item.quantity(), unitName, pu.getSalePrice());

            OrderStockCheckResponse.CheckedLine checkedLine = new OrderStockCheckResponse.CheckedLine(
                    product.getId(),
                    product.getName(),
                    pu.getId(),
                    unitName,
                    item.quantity(),
                    pu.getConversionRate(),
                    requiredBaseQty,
                    pu.getSalePrice(),
                    lineTotal,
                    invoiceLabel
            );
            checkedLines.add(checkedLine);
            linesByProduct.computeIfAbsent(product.getId(), k -> new ArrayList<>()).add(checkedLine);
        }

        // Kiểm tra tồn kho cộng dồn mọi dòng cùng sản phẩm (VD: 1 Thùng + 3 Lon = 27 Lon)
        List<OrderStockCheckResponse.StockShortage> shortages = new ArrayList<>();
        for (Map.Entry<Long, List<OrderStockCheckResponse.CheckedLine>> entry : linesByProduct.entrySet()) {
            Long productId = entry.getKey();
            Product product = productCache.get(productId);
            if (!Boolean.TRUE.equals(product.getTrackInventory())) {
                continue;
            }

            List<OrderStockCheckResponse.CheckedLine> productLines = entry.getValue();
            BigDecimal totalRequiredBase = productLines.stream()
                    .map(OrderStockCheckResponse.CheckedLine::requiredBaseQuantity)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal availableBase = productInventoryRepository
                    .findByProductIdAndBranchId(productId, branch.getId())
                    .map(ProductInventory::getQuantityOnHand)
                    .orElse(BigDecimal.ZERO);

            if (!allowNegativeStock && availableBase.compareTo(totalRequiredBase) < 0) {
                String baseUnitName = getBaseUnitName(productId);
                String message;
                if (productLines.size() == 1) {
                    OrderStockCheckResponse.CheckedLine single = productLines.getFirst();
                    message = StockFormatUtils.formatInsufficientStockMessage(
                            availableBase,
                            baseUnitName,
                            single.quantity(),
                            single.unitName(),
                            totalRequiredBase
                    );
                } else {
                    String lineSummary = productLines.stream()
                            .map(l -> StockFormatUtils.formatQuantity(l.quantity()) + " " + l.unitName())
                            .collect(Collectors.joining(" + "));
                    message = "Chỉ còn " + StockFormatUtils.formatQuantity(availableBase) + " " + baseUnitName
                            + ", không đủ " + lineSummary
                            + " (" + StockFormatUtils.formatQuantity(totalRequiredBase) + " " + baseUnitName + ")";
                }

                shortages.add(new OrderStockCheckResponse.StockShortage(
                        productId,
                        product.getName(),
                        availableBase,
                        totalRequiredBase,
                        baseUnitName,
                        message
                ));
            }
        }

        boolean valid = shortages.isEmpty();
        return new OrderStockCheckResponse(valid, allowNegativeStock, branch.getId(), checkedLines, shortages);
    }

    @Override
    @Transactional
    public SaleStockDeductResponse deductStockForSale(SaleStockDeductRequest request) {
        OrderStockCheckResponse check = checkOrderStock(new OrderStockCheckRequest(request.branchId(), request.items()));
        if (!check.valid()) {
            String combinedError = check.shortages().stream()
                    .map(OrderStockCheckResponse.StockShortage::message)
                    .collect(Collectors.joining("; "));
            throw new CommonException(CommonErrorCode.INSUFFICIENT_STOCK, combinedError);
        }

        Long branchId = check.branchId();
        List<SaleStockDeductResponse.DeductedLine> deductedLines = new ArrayList<>();

        for (OrderStockCheckResponse.CheckedLine line : check.lines()) {
            Product product = productRepository.findById(line.productId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID));

            BigDecimal newBalance;
            if (Boolean.TRUE.equals(product.getTrackInventory())) {
                ProductInventory inv = productInventoryRepository
                        .findByProductIdAndBranchId(line.productId(), branchId)
                        .orElseGet(() -> productInventoryRepository.save(ProductInventory.builder()
                                .productId(line.productId())
                                .branchId(branchId)
                                .quantityOnHand(BigDecimal.ZERO)
                                .averageCost(BigDecimal.ZERO)
                                .build()));

                newBalance = inv.getQuantityOnHand().subtract(line.requiredBaseQuantity());
                inv.setQuantityOnHand(newBalance);
                productInventoryRepository.save(inv);

                BigDecimal baseCost = inv.getAverageCost();
                BigDecimal unitCost = baseCost.multiply(BigDecimal.valueOf(line.conversionRate()));

                inventoryMovementRepository.save(InventoryMovement.builder()
                        .productId(line.productId())
                        .productUnitId(line.productUnitId())
                        .branchId(branchId)
                        .movementType(MovementType.SALE_OUT)
                        .referenceType(MovementReferenceType.SALE_ORDER)
                        .referenceId(request.orderCode())
                        .unitQuantity(line.quantity().negate())
                        .conversionRate(line.conversionRate())
                        .baseQuantity(line.requiredBaseQuantity().negate())
                        .unitCost(unitCost)
                        .baseUnitCost(baseCost)
                        .balanceAfter(newBalance)
                        .note("Bán hàng: " + line.invoiceLineLabel())
                        .build());
            } else {
                // Sản phẩm không quản lý tồn vẫn ghi nhận giao dịch với tồn giữ nguyên 0 để bảo toàn lịch sử bán
                newBalance = BigDecimal.ZERO;
                inventoryMovementRepository.save(InventoryMovement.builder()
                        .productId(line.productId())
                        .productUnitId(line.productUnitId())
                        .branchId(branchId)
                        .movementType(MovementType.SALE_OUT)
                        .referenceType(MovementReferenceType.SALE_ORDER)
                        .referenceId(request.orderCode())
                        .unitQuantity(line.quantity().negate())
                        .conversionRate(line.conversionRate())
                        .baseQuantity(line.requiredBaseQuantity().negate())
                        .balanceAfter(BigDecimal.ZERO)
                        .note("Bán hàng (không quản lý tồn): " + line.invoiceLineLabel())
                        .build());
            }

            String formattedRemaining = formatStock(line.productId(), newBalance);
            deductedLines.add(new SaleStockDeductResponse.DeductedLine(
                    line.productId(),
                    line.productName(),
                    line.productUnitId(),
                    line.unitName(),
                    line.quantity(),
                    line.conversionRate(),
                    line.requiredBaseQuantity(),
                    line.salePrice(),
                    line.invoiceLineLabel(),
                    newBalance,
                    formattedRemaining
            ));
        }

        return new SaleStockDeductResponse(request.orderCode(), branchId, deductedLines);
    }

    @Override
    @Transactional
    public PurchaseStockReceiveResponse receiveStockForPurchase(PurchaseStockReceiveRequest request) {
        Branch branch = resolveBranch(request.branchId());
        boolean canViewCost = SecurityContextUtils.hasAuthority("product_cost.view");
        List<PurchaseStockReceiveResponse.ReceivedLine> receivedLines = new ArrayList<>();

        for (PurchaseStockReceiveRequest.PurchaseLineItem item : request.items()) {
            Product product = productRepository.findById(item.productId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID));
            if (!Boolean.TRUE.equals(product.getActive())) {
                throw new CommonException(CommonErrorCode.PRODUCT_INACTIVE);
            }

            ProductUnit pu = productUnitRepository.findById(item.productUnitId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_UNIT_ID));
            if (!pu.getProductId().equals(product.getId())) {
                throw new CommonException(CommonErrorCode.PRODUCT_UNIT_NOT_BELONG_TO_PRODUCT);
            }
            if (!Boolean.TRUE.equals(pu.getActive())) {
                throw new CommonException(CommonErrorCode.PRODUCT_UNIT_INACTIVE);
            }

            validateQuantityScale(product, pu, item.quantity());

            String unitName = unitRepository.findById(pu.getUnitId()).map(Unit::getName).orElse("");
            BigDecimal rate = BigDecimal.valueOf(pu.getConversionRate());
            BigDecimal addedBaseQty = item.quantity().multiply(rate);

            // HH-03: Nhập 1 thùng giá 180.000 -> giá vốn tính 7.500 đ/lon
            BigDecimal baseUnitCost = item.purchaseUnitPrice().divide(rate, 4, RoundingMode.HALF_UP);

            ProductInventory inv = productInventoryRepository
                    .findByProductIdAndBranchId(product.getId(), branch.getId())
                    .orElseGet(() -> productInventoryRepository.save(ProductInventory.builder()
                            .productId(product.getId())
                            .branchId(branch.getId())
                            .quantityOnHand(BigDecimal.ZERO)
                            .averageCost(BigDecimal.ZERO)
                            .build()));

            BigDecimal currentQty = inv.getQuantityOnHand();
            BigDecimal currentAvgCost = inv.getAverageCost();
            BigDecimal newBalance = currentQty.add(addedBaseQty);

            // HH-01: Giá vốn tự tính bình quân gia quyền khi nhập hàng
            BigDecimal newAverageCost;
            if (currentQty.compareTo(BigDecimal.ZERO) > 0 && newBalance.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal currentValue = currentQty.multiply(currentAvgCost);
                BigDecimal incomingValue = addedBaseQty.multiply(baseUnitCost);
                newAverageCost = currentValue.add(incomingValue).divide(newBalance, 4, RoundingMode.HALF_UP);
            } else {
                newAverageCost = baseUnitCost;
            }

            if (Boolean.TRUE.equals(product.getTrackInventory())) {
                inv.setQuantityOnHand(newBalance);
            }
            inv.setAverageCost(newAverageCost);
            productInventoryRepository.save(inv);

            inventoryMovementRepository.save(InventoryMovement.builder()
                    .productId(product.getId())
                    .productUnitId(pu.getId())
                    .branchId(branch.getId())
                    .movementType(MovementType.PURCHASE_IN)
                    .referenceType(MovementReferenceType.PURCHASE_RECEIPT)
                    .referenceId(request.receiptCode())
                    .unitQuantity(item.quantity())
                    .conversionRate(pu.getConversionRate())
                    .baseQuantity(addedBaseQty)
                    .unitCost(item.purchaseUnitPrice())
                    .baseUnitCost(baseUnitCost)
                    .balanceAfter(inv.getQuantityOnHand())
                    .note("Nhập hàng: " + StockFormatUtils.formatQuantity(item.quantity()) + " " + unitName)
                    .build());

            String formattedNewStock = formatStock(product.getId(), inv.getQuantityOnHand());
            receivedLines.add(new PurchaseStockReceiveResponse.ReceivedLine(
                    product.getId(),
                    product.getName(),
                    pu.getId(),
                    unitName,
                    item.quantity(),
                    pu.getConversionRate(),
                    addedBaseQty,
                    canViewCost ? item.purchaseUnitPrice() : null,
                    canViewCost ? baseUnitCost : null,
                    canViewCost ? newAverageCost : null,
                    inv.getQuantityOnHand(),
                    formattedNewStock
            ));
        }

        return new PurchaseStockReceiveResponse(request.receiptCode(), branch.getId(), receivedLines);
    }

    /**
     * HH-03: Số lượng theo đơn vị lớn luôn là số nguyên.
     * HH-01: Đơn vị cơ bản chỉ được bán số lẻ (3 chữ số thập phân) khi allowFractionalSale = true.
     */
    private void validateQuantityScale(Product product, ProductUnit pu, BigDecimal quantity) {
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new CommonException(CommonErrorCode.QUANTITY_POSITIVE);
        }
        if (pu.getConversionRate() > 1 && !StockFormatUtils.isWholeNumber(quantity)) {
            throw new CommonException(CommonErrorCode.QUANTITY_MUST_BE_INTEGER);
        }
        if (pu.getConversionRate() == 1
                && !Boolean.TRUE.equals(product.getAllowFractionalSale())
                && !StockFormatUtils.isWholeNumber(quantity)) {
            throw new CommonException(CommonErrorCode.QUANTITY_MUST_BE_INTEGER);
        }
    }

    private Branch resolveBranch(Long branchId) {
        if (branchId == null) {
            return branchService.getDefaultOrFirstActiveBranch();
        }
        return branchRepository.findById(branchId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_BRANCH_ID));
    }

    private String getBaseUnitName(Long productId) {
        return productUnitRepository.findByProductIdAndIsBaseUnitTrueAndActiveTrue(productId)
                .flatMap(pu -> unitRepository.findById(pu.getUnitId()))
                .map(Unit::getName)
                .orElse("đơn vị");
    }

    private String formatStock(Long productId, BigDecimal baseQty) {
        List<ProductUnit> activeUnits = productUnitRepository.findAllByProductIdAndActiveTrue(productId);
        if (activeUnits.isEmpty()) {
            return StockFormatUtils.formatQuantity(baseQty);
        }
        Set<Long> unitIds = activeUnits.stream().map(ProductUnit::getUnitId).collect(Collectors.toSet());
        Map<Long, String> unitNames = unitRepository.findAllById(unitIds).stream()
                .collect(Collectors.toMap(Unit::getId, Unit::getName));

        List<StockFormatUtils.UnitDescriptor> descriptors = activeUnits.stream()
                .map(pu -> new StockFormatUtils.UnitDescriptor(
                        unitNames.getOrDefault(pu.getUnitId(), ""),
                        pu.getConversionRate(),
                        Boolean.TRUE.equals(pu.getIsBaseUnit())
                ))
                .toList();
        return StockFormatUtils.formatStockBreakdown(baseQty, descriptors);
    }
}
