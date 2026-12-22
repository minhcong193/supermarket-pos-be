package minhtc.vn.supermarketposbackend.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * BC-04 & Mục 3.5: Báo cáo tồn kho, xuất - nhập - tồn.
 * Thiếu quyền product_cost.view thì bỏ hẳn các trường giá vốn & giá trị tồn, chỉ hiện số lượng.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StockReportResponse(
        LocalDate fromDate,
        LocalDate toDate,
        Long branchId,
        Long totalStockValue,
        List<Item> items
) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Item(
            Long productId,
            String productSku,
            String productName,
            BigDecimal openingQuantity,
            BigDecimal totalInbound,
            BigDecimal totalOutbound,
            BigDecimal closingOnHand,
            BigDecimal reservedQuantity,
            BigDecimal availableQuantity,
            Long averageCost,
            Long closingStockValue
    ) {
    }
}