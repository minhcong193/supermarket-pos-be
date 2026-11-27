package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Entity
@Table(name = "employees")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Employee extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "employees_seq")
    @SequenceGenerator(name = "employees_seq", sequenceName = "employees_id_seq", allocationSize = 20)
    private Long id;

    /** CHECK: char_length(trim(name)) BETWEEN 2 AND 100 */
    @NotBlank(message = "Employee name must not be blank")
    @Size(min = 2, max = 100, message = "Employee name must be between 2 and 100 characters")
    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @NotBlank(message = "username must not be blank")
    @Size(max = 50, message = "username must not exceed 50 characters")
    @Column(name = "username", nullable = false, unique = true, length = 50)
    private String username;

    /** FK → roles.id (no object reference, ID only) */
    @NotNull(message = "Role ID must not be null")
    @Column(name = "role_id", nullable = false)
    private Long roleId;

    /**
     * CHECK: status IN ('invited','active','locked','offboarded')
     */
    @NotBlank(message = "Status must not be blank")
    @Pattern(
            regexp = "invited|active|locked|offboarded",
            message = "Status must be one of: invited, active, locked, offboarded"
    )
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private String status = "active";
}
