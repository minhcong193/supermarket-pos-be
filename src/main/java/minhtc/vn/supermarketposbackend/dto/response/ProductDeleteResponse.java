package minhtc.vn.supermarketposbackend.dto.response;

public record ProductDeleteResponse(
        Long productId,
        String sku,
        String name,
        boolean hardDeleted,
        boolean discontinued,
        String message
) {
}
