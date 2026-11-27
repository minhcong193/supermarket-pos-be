package minhtc.vn.supermarketposbackend.dto.response;

public record ProductUnitResponse(Long productId,
                                  String productName,
                                  Long productUnitId,
                                  String unitName,
                                  int conversionRate,
                                  Long salePrice
) {
}
