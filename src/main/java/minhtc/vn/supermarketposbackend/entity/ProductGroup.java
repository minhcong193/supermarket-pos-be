package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Entity
@Table(name = "product_group")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductGroup extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "product_group_seq")
    @SequenceGenerator(name = "product_group_seq", sequenceName = "product_group_id_seq", allocationSize = 1)
    private Long id;

    /** FK → product_group.id (ID only, no object reference) */
    @Column(name = "parent_id")
    private Long parentId;

    /** CHECK: BTRIM(name) <> '' */
    @NotBlank(message = "Product group name must not be blank")
    @Size(max = 200, message = "Product group name must not exceed 200 characters")
    @Column(name = "name", nullable = false, length = 200)
    private String name;

    /** CHECK: BTRIM(code) <> '', UNIQUE (case-insensitive) */
    @NotBlank(message = "Product group code must not be blank")
    @Size(max = 50, message = "Product group code must not exceed 50 characters")
    @Column(name = "code", nullable = false, length = 50)
    private String code;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @NotNull(message = "Active flag must not be null")
    @Column(name = "active", nullable = false)
    @Builder.Default
    private Boolean active = true;
}
