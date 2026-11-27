package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Entity
@Table(name = "product")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Product extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "product_seq")
    @SequenceGenerator(name = "product_seq", sequenceName = "product_id_seq", allocationSize = 1)
    private Long id;

    /** CHECK: CHAR_LENGTH(BTRIM(name)) BETWEEN 3 AND 200 */
    @NotBlank(message = "Product name must not be blank")
    @Size(min = 3, max = 200, message = "Product name must be between 3 and 200 characters")
    @Column(name = "name", nullable = false, length = 200)
    private String name;

    /** CHECK: BTRIM(normalized_name) <> '' */
    @NotBlank(message = "Normalized name must not be blank")
    @Size(max = 200, message = "Normalized name must not exceed 200 characters")
    @Column(name = "normalized_name", nullable = false, length = 200)
    private String normalizedName;

    /** CHECK: BTRIM(sku) <> '', UNIQUE (case-insensitive) */
    @NotBlank(message = "Product SKU must not be blank")
    @Size(max = 50, message = "Product SKU must not exceed 50 characters")
    @Column(name = "sku", nullable = false, length = 50)
    private String sku;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Size(max = 500, message = "Image storage key must not exceed 500 characters")
    @Column(name = "image_storage_key", length = 500)
    private String imageStorageKey;

    @NotNull(message = "Allow fractional sale flag must not be null")
    @Column(name = "allow_fractional_sale", nullable = false)
    @Builder.Default
    private Boolean allowFractionalSale = false;

    @NotNull(message = "Track inventory flag must not be null")
    @Column(name = "track_inventory", nullable = false)
    @Builder.Default
    private Boolean trackInventory = true;

    /** FK → product_group.id (ID only, no object reference) */
    @Column(name = "group_id")
    private Long groupId;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @NotNull(message = "Active flag must not be null")
    @Column(name = "active", nullable = false)
    @Builder.Default
    private Boolean active = true;
}
