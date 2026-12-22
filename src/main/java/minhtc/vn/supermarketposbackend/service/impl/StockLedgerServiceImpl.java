package minhtc.vn.supermarketposbackend.service.impl;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.entity.InventoryMovement;
import minhtc.vn.supermarketposbackend.entity.ProductInventory;
import minhtc.vn.supermarketposbackend.enums.MovementReferenceType;
import minhtc.vn.supermarketposbackend.enums.MovementType;
import minhtc.vn.supermarketposbackend.repository.InventoryMovementRepository;
import minhtc.vn.supermarketposbackend.repository.ProductInventoryRepository;
import minhtc.vn.supermarketposbackend.service.ReservedStockProvider;
import minhtc.vn.supermarketposbackend.service.StockLedgerService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StockLedgerServiceImpl implements StockLedgerService {

    private final EntityManager entityManager;
    private final ProductInventoryRepository productInventoryRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final ReservedStockProvider reservedStockProvider;

    @Override
    @Transactional
    public Map<Long, ProductInventory> lockBranchInventories(Long branchId, Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }

        // R-GD-02: Luôn khóa theo thứ tự productId tăng dần để tránh khóa chéo (deadlock)
        List<Long> sortedIds = productIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();

        List<ProductInventory> lockedList = entityManager.createQuery(
                        "SELECT pi FROM ProductInventory pi " +
                                "WHERE pi.branchId = :branchId AND pi.productId IN :productIds " +
                                "ORDER BY pi.productId ASC",
                        ProductInventory.class)
                .setParameter("branchId", branchId)
                .setParameter("productIds", sortedIds)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();

        Map<Long, ProductInventory> result = new LinkedHashMap<>();
        for (ProductInventory pi : lockedList) {
            result.put(pi.getProductId(), pi);
        }

        // Khởi tạo bản ghi tồn = 0 nếu chi nhánh chưa có dòng tồn cho sản phẩm này
        for (Long productId : sortedIds) {
            if (!result.containsKey(productId)) {
                long storeCost = getCurrentAverageCost(productId);
                ProductInventory created = productInventoryRepository.save(ProductInventory.builder()
                        .productId(productId)
                        .branchId(branchId)
                        .quantityOnHand(BigDecimal.ZERO)
                        .averageCost(BigDecimal.valueOf(storeCost))
                        .build());
                result.put(productId, created);
            }
        }

        return result;
    }

    @Override
    public BigDecimal getOnHandQuantity(Long branchId, Long productId) {
        return productInventoryRepository.findByProductIdAndBranchId(productId, branchId)
                .map(ProductInventory::getQuantityOnHand)
                .orElse(BigDecimal.ZERO);
    }

    @Override
    public BigDecimal getReservedQuantity(Long branchId, Long productId) {
        BigDecimal reserved = reservedStockProvider.getReservedQuantity(branchId, productId);
        return reserved != null ? reserved : BigDecimal.ZERO;
    }

    @Override
    public BigDecimal getAvailableQuantity(Long branchId, Long productId) {
        return getOnHandQuantity(branchId, productId).subtract(getReservedQuantity(branchId, productId));
    }

    @Override
    public BigDecimal getStoreWideOnHand(Long productId) {
        return productInventoryRepository.findAllByProductId(productId).stream()
                .map(ProductInventory::getQuantityOnHand)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public long getCurrentAverageCost(Long productId) {
        return productInventoryRepository.findAllByProductId(productId).stream()
                .map(ProductInventory::getAverageCost)
                .filter(Objects::nonNull)
                .findFirst()
                .map(c -> c.setScale(0, RoundingMode.HALF_UP).longValue())
                .orElse(0L);
    }

    /**
     * Mục 8.3: Giá vốn mới = (Q_tồn * C_cũ + Q_vào * P_vào) / (Q_tồn + Q_vào), làm tròn tới đồng.
     * Nếu Q_tồn <= 0 thì giá vốn mới = P_vào.
     */
    @Override
    public long calculateMovingAverageCost(
            BigDecimal currentStoreOnHand,
            long currentAverageCost,
            BigDecimal incomingBaseQty,
            BigDecimal incomingBaseUnitCost
    ) {
        BigDecimal safeInCost = incomingBaseUnitCost != null ? incomingBaseUnitCost : BigDecimal.ZERO;
        if (incomingBaseQty == null || incomingBaseQty.compareTo(BigDecimal.ZERO) <= 0) {
            return currentAverageCost;
        }
        if (currentStoreOnHand == null || currentStoreOnHand.compareTo(BigDecimal.ZERO) <= 0) {
            return safeInCost.setScale(0, RoundingMode.HALF_UP).longValue();
        }
        BigDecimal totalQty = currentStoreOnHand.add(incomingBaseQty);
        if (totalQty.compareTo(BigDecimal.ZERO) <= 0) {
            return safeInCost.setScale(0, RoundingMode.HALF_UP).longValue();
        }

        BigDecimal oldValue = currentStoreOnHand.multiply(BigDecimal.valueOf(currentAverageCost));
        BigDecimal inValue = incomingBaseQty.multiply(safeInCost);
        return oldValue.add(inValue)
                .divide(totalQty, 0, RoundingMode.HALF_UP)
                .longValue();
    }

    /**
     * Mục 8.4: Tính ngược giá vốn khi hủy phiếu nhập:
     * (Q_tồn * C_hiện_tại - Q_phiếu * P_phiếu) / (Q_tồn - Q_phiếu).
     * Mẫu số <= 0 hoặc kết quả âm thì giữ nguyên giá vốn hiện tại.
     */
    @Override
    public long calculateReverseAverageCost(
            BigDecimal currentStoreOnHand,
            long currentAverageCost,
            BigDecimal cancelledBaseQty,
            BigDecimal cancelledBaseUnitCost
    ) {
        if (currentStoreOnHand == null || cancelledBaseQty == null) {
            return currentAverageCost;
        }
        BigDecimal remainingQty = currentStoreOnHand.subtract(cancelledBaseQty);
        if (remainingQty.compareTo(BigDecimal.ZERO) <= 0) {
            return currentAverageCost;
        }
        BigDecimal safeCancelCost = cancelledBaseUnitCost != null ? cancelledBaseUnitCost : BigDecimal.ZERO;
        BigDecimal numerator = currentStoreOnHand.multiply(BigDecimal.valueOf(currentAverageCost))
                .subtract(cancelledBaseQty.multiply(safeCancelCost));
        if (numerator.compareTo(BigDecimal.ZERO) < 0) {
            return currentAverageCost;
        }
        return numerator.divide(remainingQty, 0, RoundingMode.HALF_UP).longValue();
    }

    @Override
    @Transactional
    public InventoryMovement recordOutbound(
            Long branchId,
            Long productId,
            Long productUnitId,
            BigDecimal unitQty,
            int conversionRate,
            BigDecimal baseQty,
            MovementType movementType,
            MovementReferenceType referenceType,
            String referenceId,
            String note
    ) {
        ProductInventory inv = getOrCreateBranchInventory(branchId, productId);
        long currentCost = getCurrentAverageCost(productId);
        BigDecimal newBalance = inv.getQuantityOnHand().subtract(baseQty);
        inv.setQuantityOnHand(newBalance);
        productInventoryRepository.save(inv);

        BigDecimal baseCostBd = BigDecimal.valueOf(currentCost);
        BigDecimal unitCostBd = baseCostBd.multiply(BigDecimal.valueOf(conversionRate));

        return inventoryMovementRepository.save(InventoryMovement.builder()
                .productId(productId)
                .productUnitId(productUnitId)
                .branchId(branchId)
                .movementType(movementType)
                .referenceType(referenceType)
                .referenceId(referenceId)
                .unitQuantity(unitQty.negate())
                .conversionRate(conversionRate)
                .baseQuantity(baseQty.negate())
                .unitCost(unitCostBd)
                .baseUnitCost(baseCostBd)
                .balanceAfter(newBalance)
                .note(note)
                .build());
    }

    @Override
    @Transactional
    public InventoryMovement recordInboundWithCostRecalc(
            Long branchId,
            Long productId,
            Long productUnitId,
            BigDecimal unitQty,
            int conversionRate,
            BigDecimal baseQty,
            BigDecimal unitCost,
            BigDecimal baseUnitCost,
            MovementType movementType,
            MovementReferenceType referenceType,
            String referenceId,
            String note
    ) {
        BigDecimal storeOnHandBefore = getStoreWideOnHand(productId);
        long currentCost = getCurrentAverageCost(productId);
        long newAvgCost = calculateMovingAverageCost(storeOnHandBefore, currentCost, baseQty, baseUnitCost);

        ProductInventory inv = getOrCreateBranchInventory(branchId, productId);
        BigDecimal newBalance = inv.getQuantityOnHand().add(baseQty);
        inv.setQuantityOnHand(newBalance);
        inv.setAverageCost(BigDecimal.valueOf(newAvgCost));
        productInventoryRepository.save(inv);

        syncStoreWideAverageCost(productId, newAvgCost, inv.getId());

        return inventoryMovementRepository.save(InventoryMovement.builder()
                .productId(productId)
                .productUnitId(productUnitId)
                .branchId(branchId)
                .movementType(movementType)
                .referenceType(referenceType)
                .referenceId(referenceId)
                .unitQuantity(unitQty)
                .conversionRate(conversionRate)
                .baseQuantity(baseQty)
                .unitCost(unitCost)
                .baseUnitCost(baseUnitCost)
                .balanceAfter(newBalance)
                .note(note)
                .build());
    }

    @Override
    @Transactional
    public InventoryMovement recordPurchaseCancelOutbound(
            Long branchId,
            Long productId,
            Long productUnitId,
            BigDecimal unitQty,
            int conversionRate,
            BigDecimal baseQty,
            BigDecimal unitCost,
            BigDecimal baseUnitCost,
            String referenceId,
            String note
    ) {
        BigDecimal storeOnHandBefore = getStoreWideOnHand(productId);
        long currentCost = getCurrentAverageCost(productId);
        long newAvgCost = calculateReverseAverageCost(storeOnHandBefore, currentCost, baseQty, baseUnitCost);

        ProductInventory inv = getOrCreateBranchInventory(branchId, productId);
        BigDecimal newBalance = inv.getQuantityOnHand().subtract(baseQty);
        inv.setQuantityOnHand(newBalance);
        inv.setAverageCost(BigDecimal.valueOf(newAvgCost));
        productInventoryRepository.save(inv);

        syncStoreWideAverageCost(productId, newAvgCost, inv.getId());

        return inventoryMovementRepository.save(InventoryMovement.builder()
                .productId(productId)
                .productUnitId(productUnitId)
                .branchId(branchId)
                .movementType(MovementType.PURCHASE_RETURN_OUT)
                .referenceType(MovementReferenceType.PURCHASE_RECEIPT)
                .referenceId(referenceId)
                .unitQuantity(unitQty.negate())
                .conversionRate(conversionRate)
                .baseQuantity(baseQty.negate())
                .unitCost(unitCost)
                .baseUnitCost(baseUnitCost)
                .balanceAfter(newBalance)
                .note(note)
                .build());
    }

    @Override
    @Transactional
    public InventoryMovement recordStocktakeAdjustment(
            Long branchId,
            Long productId,
            BigDecimal varianceBaseQty,
            String referenceId,
            String note
    ) {
        ProductInventory inv = getOrCreateBranchInventory(branchId, productId);
        long currentCost = getCurrentAverageCost(productId);
        BigDecimal newBalance = inv.getQuantityOnHand().add(varianceBaseQty);
        inv.setQuantityOnHand(newBalance);
        productInventoryRepository.save(inv);

        MovementType type = varianceBaseQty.compareTo(BigDecimal.ZERO) >= 0
                ? MovementType.STOCKTAKE_IN
                : MovementType.STOCKTAKE_OUT;

        return inventoryMovementRepository.save(InventoryMovement.builder()
                .productId(productId)
                .productUnitId(null)
                .branchId(branchId)
                .movementType(type)
                .referenceType(MovementReferenceType.STOCKTAKE)
                .referenceId(referenceId)
                .unitQuantity(varianceBaseQty)
                .conversionRate(1)
                .baseQuantity(varianceBaseQty)
                .unitCost(BigDecimal.valueOf(currentCost))
                .baseUnitCost(BigDecimal.valueOf(currentCost))
                .balanceAfter(newBalance)
                .note(note)
                .build());
    }

    private ProductInventory getOrCreateBranchInventory(Long branchId, Long productId) {
        return productInventoryRepository.findByProductIdAndBranchId(productId, branchId)
                .orElseGet(() -> productInventoryRepository.save(ProductInventory.builder()
                        .productId(productId)
                        .branchId(branchId)
                        .quantityOnHand(BigDecimal.ZERO)
                        .averageCost(BigDecimal.valueOf(getCurrentAverageCost(productId)))
                        .build()));
    }

    private void syncStoreWideAverageCost(Long productId, long newAvgCost, Long alreadySavedInvId) {
        BigDecimal costBd = BigDecimal.valueOf(newAvgCost);
        List<ProductInventory> allBranchInvs = productInventoryRepository.findAllByProductId(productId);
        for (ProductInventory other : allBranchInvs) {
            if (!Objects.equals(other.getId(), alreadySavedInvId)) {
                other.setAverageCost(costBd);
                productInventoryRepository.save(other);
            }
        }
    }
}