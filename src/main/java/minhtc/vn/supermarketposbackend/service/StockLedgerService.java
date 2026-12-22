package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.entity.InventoryMovement;
import minhtc.vn.supermarketposbackend.entity.ProductInventory;
import minhtc.vn.supermarketposbackend.enums.MovementReferenceType;
import minhtc.vn.supermarketposbackend.enums.MovementType;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;

/**
 * SRS-LG-PQ v1.0 — Mục 8 & R-GD-02:
 * Quản lý khóa tồn (SELECT ... FOR UPDATE theo thứ tự product_id tăng dần),
 * tồn thực / tồn giữ / tồn khả dụng, thẻ kho chỉ thêm và giá vốn bình quân gia quyền toàn cửa hàng.
 */
public interface StockLedgerService {

    /**
     * R-GD-02: Khóa dòng tồn kho theo (branchId, productId) theo thứ tự productId tăng dần để tránh deadlock.
     */
    Map<Long, ProductInventory> lockBranchInventories(Long branchId, Collection<Long> productIds);

    BigDecimal getOnHandQuantity(Long branchId, Long productId);

    BigDecimal getReservedQuantity(Long branchId, Long productId);

    BigDecimal getAvailableQuantity(Long branchId, Long productId);

    BigDecimal getStoreWideOnHand(Long productId);

    long getCurrentAverageCost(Long productId);

    /**
     * Mục 8.3: Tính giá vốn bình quân gia quyền di động khi có hàng vào kho có giá.
     */
    long calculateMovingAverageCost(
            BigDecimal currentStoreOnHand,
            long currentAverageCost,
            BigDecimal incomingBaseQty,
            BigDecimal incomingBaseUnitCost
    );

    /**
     * Mục 8.4: Tính ngược giá vốn khi Admin hủy phiếu nhập đã hoàn tất.
     */
    long calculateReverseAverageCost(
            BigDecimal currentStoreOnHand,
            long currentAverageCost,
            BigDecimal cancelledBaseQty,
            BigDecimal cancelledBaseUnitCost
    );

    /**
     * Xuất kho (bán hàng, duyệt xuất hủy, điều chỉnh giảm kiểm kê) — không đổi giá vốn.
     */
    InventoryMovement recordOutbound(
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
    );

    /**
     * Nhập kho có giá (hoàn tất phiếu nhập, hủy đơn, phiếu trả hàng) — tính lại giá vốn bình quân toàn cửa hàng.
     */
    InventoryMovement recordInboundWithCostRecalc(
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
    );

    /**
     * Hủy phiếu nhập đã hoàn tất — trừ tồn và tính ngược giá vốn theo mục 8.4.
     */
    InventoryMovement recordPurchaseCancelOutbound(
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
    );

    /**
     * Cân bằng kiểm kê — ghi chênh lệch ± với giá vốn hiện tại, không đổi giá vốn.
     */
    InventoryMovement recordStocktakeAdjustment(
            Long branchId,
            Long productId,
            BigDecimal varianceBaseQty,
            String referenceId,
            String note
    );
}