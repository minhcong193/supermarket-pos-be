package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Entity
@Table(
        name = "roles_permissions",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_roles_permissions",
                columnNames = {"role_id", "function_id", "action_id"}
        )
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RolePermission extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "roles_permissions_seq")
    @SequenceGenerator(name = "roles_permissions_seq", sequenceName = "roles_permissions_id_seq", allocationSize = 20)
    private Long id;

    /** FK → roles.id (ID only, no object reference) */
    @NotNull(message = "Role ID must not be null")
    @Column(name = "role_id", nullable = false)
    private Long roleId;

    /** FK → functions.id (ID only, no object reference) */
    @NotNull(message = "Function ID must not be null")
    @Column(name = "function_id", nullable = false)
    private Long functionId;

    /** FK → actions.id (ID only, no object reference) */
    @NotNull(message = "Action ID must not be null")
    @Column(name = "action_id", nullable = false)
    private Long actionId;

    @Column(name = "active")
    @Builder.Default
    private Boolean active = true;
}
