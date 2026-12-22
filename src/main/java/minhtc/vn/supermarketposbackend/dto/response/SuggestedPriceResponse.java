package minhtc.vn.supermarketposbackend.dto.response;

public record SuggestedPriceResponse(
        Long productId,
        String baseUnitName,
        Long baseSalePrice,
        Integer conversionRate,
        Long suggestedSalePrice
) {
}