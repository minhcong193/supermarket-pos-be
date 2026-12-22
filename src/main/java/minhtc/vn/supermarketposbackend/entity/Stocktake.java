package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import lombok.*;
import minhtc.vn.supermarketposbackend.enums.StocktakeStatus;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "stocktake",
        uniqueConstraints = @UniqueConstraint(name = "uq_stocktake_branch_code", columnNames = {"branch_id", "code"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Stocktake extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "stocktake_seq")
    @SequenceGenerator(name = "stocktake_seq", sequenceName = "stocktake_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private StocktakeStatus status = StocktakeStatus.COUNTING;

    @Column(name = "note", columnDefinition = "TEXT")
    private String note;

    @Column(name = "approved_by", length = 100)
    private String approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "cancelled_by", length = 100)
    private String cancelledBy;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}