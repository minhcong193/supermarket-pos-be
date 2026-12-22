package minhtc.vn.supermarketposbackend.service;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Cung cấp số lượng tồn đang bị giữ (trên các phiếu xuất hủy ở trạng thái Chờ duyệt - Mục 8.1).
 */
public interface ReservedStockProvider {

    BigDecimal getReservedQuantity(Long branchId, Long productId);

    Map<Long, BigDecimal> getReservedQuantitiesByBranch(Long branchId);
}