package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import minhtc.vn.supermarketposbackend.enums.BusinessType;
import minhtc.vn.supermarketposbackend.enums.PaperSize;
import minhtc.vn.supermarketposbackend.enums.VatMode;

@Entity
@Table(name = "store_config")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StoreConfig extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "store_config_seq")
    @SequenceGenerator(name = "store_config_seq", sequenceName = "store_config_id_seq", allocationSize = 1)
    private Long id;

    @NotBlank(message = "STORE_NAME_BLANK")
    @Size(max = 200, message = "STORE_NAME_LENGTH")
    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Size(max = 20)
    @Column(name = "phone", length = 20)
    private String phone;

    @Size(max = 100)
    @Column(name = "province", length = 100)
    private String province;

    @Size(max = 100)
    @Column(name = "ward", length = 100)
    private String ward;

    @Size(max = 255)
    @Column(name = "address_detail", length = 255)
    private String addressDetail;

    @Size(max = 20)
    @Column(name = "tax_code", length = 20)
    private String taxCode;

    @Size(max = 500)
    @Column(name = "logo_storage_key", length = 500)
    private String logoStorageKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "business_type", length = 50)
    private BusinessType businessType;

    /** Làm tròn tổng đơn: 0 (Không), 100 (mặc định), 500, 1000 */
    @NotNull
    @Column(name = "rounding_unit", nullable = false)
    @Builder.Default
    private Integer roundingUnit = 100;

    /** Cho phép bán khi hết tồn (mặc định false) */
    @NotNull
    @Column(name = "allow_negative_stock", nullable = false)
    @Builder.Default
    private Boolean allowNegativeStock = false;

    /** Thuế GTGT: NOT_APPLICABLE (mặc định), INCLUDED, EXCLUDED */
    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "vat_mode", nullable = false, length = 30)
    @Builder.Default
    private VatMode vatMode = VatMode.NOT_APPLICABLE;

    /** Bắt buộc mở ca trước khi bán (mặc định true) */
    @NotNull
    @Column(name = "require_shift_open", nullable = false)
    @Builder.Default
    private Boolean requireShiftOpen = true;

    /** Khổ in hóa đơn (mặc định K80) */
    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "paper_size", nullable = false, length = 20)
    @Builder.Default
    private PaperSize paperSize = PaperSize.K80;

    /** Tự in sau thanh toán (mặc định true) */
    @NotNull
    @Column(name = "auto_print_after_payment", nullable = false)
    @Builder.Default
    private Boolean autoPrintAfterPayment = true;

    /** Tự khóa POS sau N phút (mặc định 10 phút) */
    @NotNull
    @Min(0)
    @Column(name = "pos_auto_lock_minutes", nullable = false)
    @Builder.Default
    private Integer posAutoLockMinutes = 10;

    /** Giới hạn số chi nhánh đang hoạt động theo gói (mặc định 1) */
    @NotNull
    @Min(1)
    @Column(name = "max_active_branches", nullable = false)
    @Builder.Default
    private Integer maxActiveBranches = 1;

    @NotNull
    @Column(name = "setup_step", nullable = false)
    @Builder.Default
    private Integer setupStep = 0;

    @NotNull
    @Column(name = "setup_completed", nullable = false)
    @Builder.Default
    private Boolean setupCompleted = false;

    @NotNull
    @Column(name = "setup_skipped", nullable = false)
    @Builder.Default
    private Boolean setupSkipped = false;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
