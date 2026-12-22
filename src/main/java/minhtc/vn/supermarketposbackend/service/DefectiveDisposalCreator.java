package minhtc.vn.supermarketposbackend.service;

import java.math.BigDecimal;
import java.util.List;

/**
 * R-TH-07: Hàng lỗi khi trả hàng được hệ thống tự tạo kèm một phiếu xuất hủy ở trạng thái Chờ duyệt.
 */
public interface DefectiveDisposalCreator {

    record DefectiveItemInput(
            Long productId,
            Long productUnitId,
            String productName,
            String unitName,
            int conversionRate,
            BigDecimal quantity,
            BigDecimal baseQuantity
    ) {
    }

    Long createPendingDisposalFromReturn(Long branchId, Long returnOrderId, String returnCode, List<DefectiveItemInput> items);
}