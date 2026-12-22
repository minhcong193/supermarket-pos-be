package minhtc.vn.supermarketposbackend.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TopProductReportResponse(
        Long productId,
        String productSku,
        String productName,
        BigDecimal totalBaseQuantitySold,
        long netRevenue,
        Long costOfGoodsSold,
        Long grossProfit
) {
}