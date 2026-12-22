package minhtc.vn.supermarketposbackend.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;

/**
 * Mục 3.5 & 8.1: Tồn thực, tồn giữ, tồn khả dụng.
 * averageCost và stockValue bị bỏ hẳn khỏi JSON khi thiếu quyền product_cost.view.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StockAvailabilityResponse(
        Long productId,
        String productSku,
        String productName,
        Long branchId,
        BigDecimal onHandQuantity,
        BigDecimal reservedQuantity,
        BigDecimal availableQuantity,
        BigDecimal lowStockThreshold,
        Long averageCost,
        Long stockValue
) {
}