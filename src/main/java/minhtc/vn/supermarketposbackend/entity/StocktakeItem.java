package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(
        name = "stocktake_item",
        uniqueConstraints = @UniqueConstraint(name = "uq_stocktake_item_product", columnNames = {"stocktake_id", "product_id"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StocktakeItem {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "stocktake_item_seq")
    @SequenceGenerator(name = "stocktake_item_seq", sequenceName = "stocktake_item_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "stocktake_id", nullable = false)
    private Long stocktakeId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;

    @Column(name = "counted_base_quantity", nullable = false, precision = 19, scale = 3)
    private BigDecimal countedBaseQuantity;

    /** Tồn thực tại thời điểm duyệt (Mục 8.4) */
    @Column(name = "system_base_quantity", precision = 19, scale = 3)
    private BigDecimal systemBaseQuantity;

    @Column(name = "variance_base_quantity", precision = 19, scale = 3)
    private BigDecimal varianceBaseQuantity;

    @Column(name = "unit_cost_at_approval")
    private Long unitCostAtApproval;
}