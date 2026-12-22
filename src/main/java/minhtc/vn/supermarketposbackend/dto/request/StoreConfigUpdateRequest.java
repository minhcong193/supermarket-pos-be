package minhtc.vn.supermarketposbackend.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import minhtc.vn.supermarketposbackend.enums.BusinessType;
import minhtc.vn.supermarketposbackend.enums.PaperSize;
import minhtc.vn.supermarketposbackend.enums.VatMode;

public record StoreConfigUpdateRequest(
        @NotBlank(message = "STORE_NAME_BLANK")
        @Size(max = 200, message = "STORE_NAME_LENGTH")
        String name,

        @Size(max = 20)
        String phone,

        @Size(max = 100)
        String province,

        @Size(max = 100)
        String ward,

        @Size(max = 255)
        String addressDetail,

        @Size(max = 20)
        String taxCode,

        BusinessType businessType,

        Integer roundingUnit,

        Boolean allowNegativeStock,

        VatMode vatMode,

        Boolean requireShiftOpen,

        PaperSize paperSize,

        Boolean autoPrintAfterPayment,

        @Min(value = 0, message = "STORE_POS_AUTO_LOCK_MIN")
        Integer posAutoLockMinutes,

        @Min(value = 1, message = "STORE_MAX_BRANCHES_MIN")
        Integer maxActiveBranches,

        Long version
) {
}
