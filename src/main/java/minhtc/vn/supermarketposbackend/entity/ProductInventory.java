package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "product_inventory")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductInventory extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "product_inventory_seq")
    @SequenceGenerator(name = "product_inventory_seq", sequenceName = "product_inventory_id_seq", allocationSize = 1)
    private Long id;

    /** FK → product.id (UNIQUE, ID only, no object reference) */
    @NotNull(message = "Product ID must not be null")
    @Column(name = "product_id", nullable = false, unique = true)
    private Long productId;

    @NotNull(message = "Quantity on hand must not be null")
    @Column(name = "quantity_on_hand", nullable = false, precision = 19, scale = 3)
    @Builder.Default
    private BigDecimal quantityOnHand = BigDecimal.ZERO;

    /** CHECK: low_stock_threshold IS NULL OR low_stock_threshold >= 0 */
    @DecimalMin(value = "0.0", message = "Low stock threshold must be greater than or equal to 0")
    @Column(name = "low_stock_threshold", precision = 19, scale = 3)
    private BigDecimal lowStockThreshold;

    /** CHECK: average_cost >= 0 */
    @NotNull(message = "Average cost must not be null")
    @DecimalMin(value = "0.0", message = "Average cost must be greater than or equal to 0")
    @Column(name = "average_cost", nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal averageCost = BigDecimal.ZERO;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
