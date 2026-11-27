package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Entity
@Table(name = "functions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Function extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "functions_seq")
    @SequenceGenerator(name = "functions_seq", sequenceName = "functions_id_seq", allocationSize = 20)
    private Long id;

    /**
     * UNIQUE, CHECK: code ~ '^[a-z][a-z0-9_]*$'
     * Example: staff, role, product, order, report_sales
     */
    @NotBlank(message = "Function code must not be blank")
    @Size(max = 50, message = "Function code must not exceed 50 characters")
    @Pattern(
            regexp = "^[a-z][a-z0-9_]*$",
            message = "Function code must start with a lowercase letter and contain only lowercase letters, digits, or underscores"
    )
    @Column(name = "code", nullable = false, unique = true, length = 50)
    private String code;

    @NotBlank(message = "Function name must not be blank")
    @Size(max = 100, message = "Function name must not exceed 100 characters")
    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Size(max = 255, message = "Description must not exceed 255 characters")
    @Column(name = "description", length = 255)
    private String description;

    @NotNull(message = "Active flag must not be null")
    @Column(name = "active", nullable = false)
    @Builder.Default
    private Boolean active = true;
}
