package minhtc.vn.supermarketposbackend.dto.response;

import minhtc.vn.supermarketposbackend.enums.PaperSize;
import minhtc.vn.supermarketposbackend.enums.VatMode;

import java.time.LocalDateTime;

public record StoreConfigSnapshot(
        String storeName,
        String phone,
        String fullAddress,
        String taxCode,
        String logoUrl,
        Integer roundingUnit,
        Boolean allowNegativeStock,
        VatMode vatMode,
        Boolean requireShiftOpen,
        PaperSize paperSize,
        Boolean autoPrintAfterPayment,
        Integer posAutoLockMinutes,
        Long configVersion,
        LocalDateTime updatedAt,
        int syncIntervalSeconds
) {
}
