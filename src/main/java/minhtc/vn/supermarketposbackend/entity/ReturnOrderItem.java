package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "return_order_item")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReturnOrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "return_order_item_seq")
    @SequenceGenerator(name = "return_order_item_seq", sequenceName = "return_order_item_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "return_order_id", nullable = false)
    private Long returnOrderId;

    @Column(name = "original_order_item_id", nullable = false)
    private Long originalOrderItemId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "product_unit_id", nullable = false)
    private Long productUnitId;

    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;

    @Column(name = "unit_name", nullable = false, length = 100)
    private String unitName;

    @Column(name = "conversion_rate", nullable = false)
    @Builder.Default
    private Integer conversionRate = 1;

    @Column(name = "quantity", nullable = false, precision = 19, scale = 3)
    private BigDecimal quantity;

    @Column(name = "base_quantity", nullable = false, precision = 19, scale = 3)
    private BigDecimal baseQuantity;

    @Column(name = "refund_amount", nullable = false)
    private Long refundAmount;

    @Column(name = "base_unit_cost", nullable = false)
    @Builder.Default
    private Long baseUnitCost = 0L;

    @Column(name = "defective", nullable = false)
    @Builder.Default
    private Boolean defective = false;
}