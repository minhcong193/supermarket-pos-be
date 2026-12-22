package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import lombok.*;
import minhtc.vn.supermarketposbackend.enums.WorkShiftStatus;

import java.time.LocalDateTime;

@Entity
@Table(name = "work_shift")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkShift extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "work_shift_seq")
    @SequenceGenerator(name = "work_shift_seq", sequenceName = "work_shift_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "opened_by", nullable = false, length = 100)
    private String openedBy;

    @Column(name = "closed_by", length = 100)
    private String closedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private WorkShiftStatus status = WorkShiftStatus.OPEN;

    @Column(name = "opening_cash", nullable = false)
    @Builder.Default
    private Long openingCash = 0L;

    /** Tiền mặt thực thu từ đơn (đã trừ tiền thừa) */
    @Column(name = "cash_sales_net", nullable = false)
    @Builder.Default
    private Long cashSalesNet = 0L;

    /** Tiền mặt hoàn cho phiếu trả, hủy đơn và đổi hàng */
    @Column(name = "cash_refunds", nullable = false)
    @Builder.Default
    private Long cashRefunds = 0L;

    /** R-CA-03: Tiền mặt dự kiến = openingCash + cashSalesNet - cashRefunds */
    @Column(name = "expected_cash", nullable = false)
    @Builder.Default
    private Long expectedCash = 0L;

    @Column(name = "actual_cash")
    private Long actualCash;

    @Column(name = "cash_difference")
    private Long cashDifference;

    @Column(name = "close_note", columnDefinition = "TEXT")
    private String closeNote;

    @Column(name = "opened_at", nullable = false)
    private LocalDateTime openedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}