package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "return_order",
        uniqueConstraints = @UniqueConstraint(name = "uq_return_order_branch_code", columnNames = {"branch_id", "code"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReturnOrder extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "return_order_seq")
    @SequenceGenerator(name = "return_order_seq", sequenceName = "return_order_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "original_order_id", nullable = false)
    private Long originalOrderId;

    @Column(name = "shift_id")
    private Long shiftId;

    @Column(name = "exchange_order_id")
    private Long exchangeOrderId;

    @Column(name = "auto_disposal_note_id")
    private Long autoDisposalNoteId;

    @Column(name = "items_refund_total", nullable = false)
    @Builder.Default
    private Long itemsRefundTotal = 0L;

    @Column(name = "rounding_refund_amount", nullable = false)
    @Builder.Default
    private Long roundingRefundAmount = 0L;

    @Column(name = "total_refund", nullable = false)
    @Builder.Default
    private Long totalRefund = 0L;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}