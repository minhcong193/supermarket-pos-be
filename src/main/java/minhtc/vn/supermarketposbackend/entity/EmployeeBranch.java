package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Entity
@Table(
        name = "employee_branch",
        uniqueConstraints = @UniqueConstraint(name = "uq_employee_branch", columnNames = {"employee_id", "branch_id"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeBranch extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "employee_branch_seq")
    @SequenceGenerator(name = "employee_branch_seq", sequenceName = "employee_branch_id_seq", allocationSize = 1)
    private Long id;

    @NotNull
    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @NotNull
    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @NotNull
    @Column(name = "is_primary", nullable = false)
    @Builder.Default
    private Boolean isPrimary = false;
}
