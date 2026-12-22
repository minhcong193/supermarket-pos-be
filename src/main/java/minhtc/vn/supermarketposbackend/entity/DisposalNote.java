package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import lombok.*;
import minhtc.vn.supermarketposbackend.enums.DisposalNoteStatus;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "disposal_note",
        uniqueConstraints = @UniqueConstraint(name = "uq_disposal_note_branch_code", columnNames = {"branch_id", "code"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DisposalNote extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "disposal_note_seq")
    @SequenceGenerator(name = "disposal_note_seq", sequenceName = "disposal_note_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private DisposalNoteStatus status = DisposalNoteStatus.DRAFT;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "source_return_id")
    private Long sourceReturnId;

    @Column(name = "approved_by", length = 100)
    private String approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "rejected_by", length = 100)
    private String rejectedBy;

    @Column(name = "rejected_at")
    private LocalDateTime rejectedAt;

    @Column(name = "reject_reason", columnDefinition = "TEXT")
    private String rejectReason;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}