package minhtc.vn.supermarketposbackend.dto.response;

import minhtc.vn.supermarketposbackend.enums.BusinessType;
import minhtc.vn.supermarketposbackend.enums.PaperSize;
import minhtc.vn.supermarketposbackend.enums.VatMode;

import java.time.LocalDateTime;

public record StoreConfigResponse(
        Long id,
        String name,
        String phone,
        String province,
        String ward,
        String addressDetail,
        String fullAddress,
        String taxCode,
        String logoStorageKey,
        String logoUrl,
        BusinessType businessType,
        Integer roundingUnit,
        Boolean allowNegativeStock,
        VatMode vatMode,
        Boolean requireShiftOpen,
        PaperSize paperSize,
        Boolean autoPrintAfterPayment,
        Integer posAutoLockMinutes,
        Integer maxActiveBranches,
        Integer setupStep,
        Boolean setupCompleted,
        Boolean setupSkipped,
        Long version,
        LocalDateTime updatedAt
) {
}
