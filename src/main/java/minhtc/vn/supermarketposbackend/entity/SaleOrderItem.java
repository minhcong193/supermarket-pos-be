package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import lombok.*;
import minhtc.vn.supermarketposbackend.enums.DiscountType;

import java.math.BigDecimal;

@Entity
@Table(name = "sale_order_item")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SaleOrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sale_order_item_seq")
    @SequenceGenerator(name = "sale_order_item_seq", sequenceName = "sale_order_item_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "product_unit_id", nullable = false)
    private Long productUnitId;

    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;

    @Column(name = "product_sku", length = 50)
    private String productSku;

    @Column(name = "unit_name", nullable = false, length = 100)
    private String unitName;

    @Column(name = "conversion_rate", nullable = false)
    @Builder.Default
    private Integer conversionRate = 1;

    @Column(name = "quantity", nullable = false, precision = 19, scale = 3)
    private BigDecimal quantity;

    @Column(name = "base_quantity", nullable = false, precision = 19, scale = 3)
    private BigDecimal baseQuantity;

    @Column(name = "returned_quantity", nullable = false, precision = 19, scale = 3)
    @Builder.Default
    private BigDecimal returnedQuantity = BigDecimal.ZERO;

    @Column(name = "refunded_amount", nullable = false)
    @Builder.Default
    private Long refundedAmount = 0L;

    @Column(name = "unit_price", nullable = false)
    private Long unitPrice;

    @Column(name = "price_overridden", nullable = false)
    @Builder.Default
    private Boolean priceOverridden = false;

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

    @Column(name = "line_net_before_order_d", nullable = false)
    private Long lineNetBeforeOrderDiscount;

    @Column(name = "allocated_order_discount", nullable = false)
    @Builder.Default
    private Long allocatedOrderDiscount = 0L;

    @Column(name = "line_after_allocation", nullable = false)
    private Long lineAfterAllocation;

    @Column(name = "tax_rate", nullable = false)
    @Builder.Default
    private Integer taxRate = 0;

    @Column(name = "tax_amount", nullable = false)
    @Builder.Default
    private Long taxAmount = 0L;

    @Column(name = "line_refundable_total", nullable = false)
    private Long lineRefundableTotal;

    /** Giá vốn đơn vị cơ bản tại thời điểm bán (không đổi về sau) */
    @Column(name = "base_unit_cost", nullable = false)
    @Builder.Default
    private Long baseUnitCost = 0L;

    @Column(name = "invoice_line_label", length = 255)
    private String invoiceLineLabel;
}