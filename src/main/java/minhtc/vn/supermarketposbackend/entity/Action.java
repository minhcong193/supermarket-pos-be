package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Entity
@Table(name = "actions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Action extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "actions_seq")
    @SequenceGenerator(name = "actions_seq", sequenceName = "actions_id_seq", allocationSize = 20)
    private Long id;

    /**
     * UNIQUE, CHECK: code IN ('view','create','update','delete','import','export')
     */
    @NotBlank(message = "Action code must not be blank")
    @Size(max = 20, message = "Action code must not exceed 20 characters")
    @Pattern(
            regexp = "view|create|update|delete|import|export",
            message = "Action code must be one of: view, create, update, delete, import, export"
    )
    @Column(name = "code", nullable = false, unique = true, length = 20)
    private String code;

    @NotBlank(message = "Action name must not be blank")
    @Size(max = 50, message = "Action name must not exceed 50 characters")
    @Column(name = "name", nullable = false, length = 50)
    private String name;

    @Size(max = 255, message = "Description must not exceed 255 characters")
    @Column(name = "description", length = 255)
    private String description;

    public void me() {
    }

}
