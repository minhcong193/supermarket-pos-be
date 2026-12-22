package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import minhtc.vn.supermarketposbackend.enums.MovementReferenceType;
import minhtc.vn.supermarketposbackend.enums.MovementType;

import java.math.BigDecimal;

@Entity
@Table(name = "inventory_movement")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventoryMovement extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "inventory_movement_seq")
    @SequenceGenerator(name = "inventory_movement_seq", sequenceName = "inventory_movement_id_seq", allocationSize = 1)
    private Long id;

    @NotNull
    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "product_unit_id")
    private Long productUnitId;

    @NotNull
    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "movement_type", nullable = false, length = 30)
    private MovementType movementType;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "reference_type", nullable = false, length = 30)
    private MovementReferenceType referenceType;

    @Column(name = "reference_id", length = 100)
    private String referenceId;

    /** Số lượng theo đơn vị giao dịch (có thể âm khi xuất hoặc dương khi nhập) */
    @NotNull
    @Column(name = "unit_quantity", nullable = false, precision = 19, scale = 3)
    private BigDecimal unitQuantity;

    @NotNull
    @Column(name = "conversion_rate", nullable = false)
    @Builder.Default
    private Integer conversionRate = 1;

    /** Số lượng quy đổi về đơn vị cơ bản (delta tồn kho) */
    @NotNull
    @Column(name = "base_quantity", nullable = false, precision = 19, scale = 3)
    private BigDecimal baseQuantity;

    /** Giá vốn / giá nhập theo đơn vị giao dịch (nếu có) */
    @Column(name = "unit_cost", precision = 19, scale = 4)
    private BigDecimal unitCost;

    /** Giá vốn theo đơn vị cơ bản (unit_cost / conversion_rate) */
    @Column(name = "base_unit_cost", precision = 19, scale = 4)
    private BigDecimal baseUnitCost;

    @NotNull
    @Column(name = "balance_after", nullable = false, precision = 19, scale = 3)
    private BigDecimal balanceAfter;

    @Column(name = "note", columnDefinition = "TEXT")
    private String note;
}
