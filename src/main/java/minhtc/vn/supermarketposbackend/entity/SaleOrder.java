package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import lombok.*;
import minhtc.vn.supermarketposbackend.enums.DiscountType;
import minhtc.vn.supermarketposbackend.enums.SaleOrderStatus;
import minhtc.vn.supermarketposbackend.enums.VatMode;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "sale_order",
        uniqueConstraints = @UniqueConstraint(name = "uq_sale_order_branch_code", columnNames = {"branch_id", "code"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SaleOrder extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sale_order_seq")
    @SequenceGenerator(name = "sale_order_seq", sequenceName = "sale_order_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "shift_id")
    private Long shiftId;

    @Column(name = "customer_id")
    private Long customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private SaleOrderStatus status = SaleOrderStatus.COMPLETED;

    @Column(name = "subtotal", nullable = false)
    @Builder.Default
    private Long subtotal = 0L;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_discount_type", length = 20)
    private DiscountType orderDiscountType;

    @Column(name = "order_discount_value", nullable = false)
    @Builder.Default
    private Long orderDiscountValue = 0L;

    @Column(name = "order_discount_amount", nullable = false)
    @Builder.Default
    private Long orderDiscountAmount = 0L;

    @Enumerated(EnumType.STRING)
    @Column(name = "vat_mode", nullable = false, length = 30)
    @Builder.Default
    private VatMode vatMode = VatMode.NOT_APPLICABLE;

    @Column(name = "total_tax", nullable = false)
    @Builder.Default
    private Long totalTax = 0L;

    @Column(name = "total_before_rounding", nullable = false)
    @Builder.Default
    private Long totalBeforeRounding = 0L;

    @Column(name = "rounding_unit", nullable = false)
    @Builder.Default
    private Integer roundingUnit = 0;

    @Column(name = "rounding_amount", nullable = false)
    @Builder.Default
    private Long roundingAmount = 0L;

    @Column(name = "rounding_label", length = 100)
    private String roundingLabel;

    @Column(name = "total_payable", nullable = false)
    @Builder.Default
    private Long totalPayable = 0L;

    @Column(name = "total_paid", nullable = false)
    @Builder.Default
    private Long totalPaid = 0L;

    @Column(name = "change_amount", nullable = false)
    @Builder.Default
    private Long changeAmount = 0L;

    @Column(name = "cash_net_received", nullable = false)
    @Builder.Default
    private Long cashNetReceived = 0L;

    @Column(name = "total_refunded", nullable = false)
    @Builder.Default
    private Long totalRefunded = 0L;

    @Column(name = "store_config_snapshot", columnDefinition = "TEXT")
    private String storeConfigSnapshot;

    @Column(name = "offline_sold_at")
    private LocalDateTime offlineSoldAt;

    @Column(name = "sold_offline", nullable = false)
    @Builder.Default
    private Boolean soldOffline = false;

    @Column(name = "sold_at", nullable = false)
    private LocalDateTime soldAt;

    @Column(name = "cancel_reason", columnDefinition = "TEXT")
    private String cancelReason;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancelled_by", length = 100)
    private String cancelledBy;

    @Column(name = "note", columnDefinition = "TEXT")
    private String note;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}