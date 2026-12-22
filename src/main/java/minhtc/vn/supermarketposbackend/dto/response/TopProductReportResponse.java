package minhtc.vn.supermarketposbackend.dto.response;

import java.math.BigDecimal;

public record TopProductReportResponse(
        Long productId,
        String productSku,
        String productName,
        BigDecimal totalBaseQuantitySold,
        long netRevenue
) {
}