package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "product_unit_inventory")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductUnitInventory extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "product_unit_inventory_seq")
    @SequenceGenerator(name = "product_unit_inventory_seq", sequenceName = "product_unit_inventory_id_seq", allocationSize = 1)
    private Long id;

    /** FK → product_unit.id (UNIQUE, ID only, no object reference) */
    @NotNull(message = "Product unit ID must not be null")
    @Column(name = "product_unit_id", nullable = false, unique = true)
    private Long productUnitId;

    /** CHECK: quantity_on_hand >= 0 */
    @NotNull(message = "Quantity on hand must not be null")
    @DecimalMin(value = "0.0", message = "Quantity on hand must be greater than or equal to 0")
    @Column(name = "quantity_on_hand", nullable = false, precision = 19, scale = 3)
    @Builder.Default
    private BigDecimal quantityOnHand = BigDecimal.ZERO;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
