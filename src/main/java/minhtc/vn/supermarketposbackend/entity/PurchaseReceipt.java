package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import lombok.*;
import minhtc.vn.supermarketposbackend.enums.DiscountType;
import minhtc.vn.supermarketposbackend.enums.PurchaseReceiptStatus;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "purchase_receipt",
        uniqueConstraints = @UniqueConstraint(name = "uq_purchase_receipt_branch_code", columnNames = {"branch_id", "code"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PurchaseReceipt extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "purchase_receipt_seq")
    @SequenceGenerator(name = "purchase_receipt_seq", sequenceName = "purchase_receipt_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "supplier_id", nullable = false)
    private Long supplierId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private PurchaseReceiptStatus status = PurchaseReceiptStatus.DRAFT;

    @Column(name = "subtotal", nullable = false)
    @Builder.Default
    private Long subtotal = 0L;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", length = 20)
    private DiscountType discountType;

    @Column(name = "discount_value", nullable = false)
    @Builder.Default
    private Long discountValue = 0L;

    @Column(name = "discount_amount", nullable = false)
    @Builder.Default
    private Long discountAmount = 0L;

    @Column(name = "total_amount", nullable = false)
    @Builder.Default
    private Long totalAmount = 0L;

    @Column(name = "note", columnDefinition = "TEXT")
    private String note;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "completed_by", length = 100)
    private String completedBy;

    @Column(name = "cancel_reason", columnDefinition = "TEXT")
    private String cancelReason;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancelled_by", length = 100)
    private String cancelledBy;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}