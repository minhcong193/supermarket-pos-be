package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.*;

@Entity
@Table(name = "product_unit")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductUnit extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "product_unit_seq")
    @SequenceGenerator(name = "product_unit_seq", sequenceName = "product_unit_id_seq", allocationSize = 1)
    private Long id;

    /** FK → product.id (ID only, no object reference) */
    @NotNull(message = "Product ID must not be null")
    @Column(name = "product_id", nullable = false)
    private Long productId;

    /** FK → unit.id (ID only, no object reference) */
    @NotNull(message = "Unit ID must not be null")
    @Column(name = "unit_id", nullable = false)
    private Long unitId;

    /** CHECK: sale_price > 0 */
    @NotNull(message = "Sale price must not be null")
    @Positive(message = "Sale price must be greater than 0")
    @Column(name = "sale_price", nullable = false)
    private Long salePrice;

    /** CHECK: barcode IS NULL OR BTRIM(barcode) <> '' */
    @Size(max = 100, message = "Barcode must not exceed 100 characters")
    @Column(name = "barcode", length = 100)
    private String barcode;

    /**
     * CHECK: (is_base_unit = TRUE AND conversion_rate = 1)
     *     OR (is_base_unit = FALSE AND conversion_rate BETWEEN 2 AND 10000)
     */
    @NotNull(message = "Conversion rate must not be null")
    @Min(value = 1, message = "Conversion rate must be at least 1")
    @Max(value = 10000, message = "Conversion rate must not exceed 10000")
    @Column(name = "conversion_rate", nullable = false)
    private Integer conversionRate;

    @NotNull(message = "Base unit flag must not be null")
    @Column(name = "is_base_unit", nullable = false)
    @Builder.Default
    private Boolean isBaseUnit = false;

    @NotNull(message = "Default sale flag must not be null")
    @Column(name = "is_default_sale", nullable = false)
    @Builder.Default
    private Boolean isDefaultSale = false;

    @NotNull(message = "Default stock-in unit flag must not be null")
    @Column(name = "is_default_stock_in_unit", nullable = false)
    @Builder.Default
    private Boolean isDefaultStockInUnit = false;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @NotNull(message = "Active flag must not be null")
    @Column(name = "active", nullable = false)
    @Builder.Default
    private Boolean active = true;
}
