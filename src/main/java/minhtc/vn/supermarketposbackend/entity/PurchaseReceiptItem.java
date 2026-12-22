package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import lombok.*;
import minhtc.vn.supermarketposbackend.enums.DiscountType;

import java.math.BigDecimal;

@Entity
@Table(name = "purchase_receipt_item")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PurchaseReceiptItem {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "purchase_receipt_item_seq")
    @SequenceGenerator(name = "purchase_receipt_item_seq", sequenceName = "purchase_receipt_item_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "receipt_id", nullable = false)
    private Long receiptId;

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

    @Column(name = "unit_price", nullable = false)
    private Long unitPrice;

    @Column(name = "line_gross", nullable = false)
    private Long lineGross;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", length = 20)
    private DiscountType discountType;

    @Column(name = "discount_value", nullable = false)
    @Builder.Default
    private Long discountValue = 0L;

    @Column(name = "line_discount_amount", nullable = false)
    @Builder.Default
    private Long lineDiscountAmount = 0L;

    @Column(name = "allocated_receipt_disc", nullable = false)
    @Builder.Default
    private Long allocatedReceiptDiscount = 0L;

    @Column(name = "line_net_amount", nullable = false)
    private Long lineNetAmount;

    @Column(name = "effective_base_unit_cost", nullable = false, precision = 19, scale = 4)
    private BigDecimal effectiveBaseUnitCost;
}