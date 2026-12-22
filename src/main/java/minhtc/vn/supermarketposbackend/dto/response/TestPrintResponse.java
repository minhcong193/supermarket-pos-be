package minhtc.vn.supermarketposbackend.dto.response;

import minhtc.vn.supermarketposbackend.enums.PaperSize;

import java.time.LocalDateTime;
import java.util.List;

public record TestPrintResponse(
        String storeName,
        String phone,
        String address,
        String taxCode,
        PaperSize paperSize,
        List<String> previewLines,
        LocalDateTime generatedAt
) {
}
