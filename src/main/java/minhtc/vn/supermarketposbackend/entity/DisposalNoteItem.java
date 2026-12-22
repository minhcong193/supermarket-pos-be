package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "disposal_note_item")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DisposalNoteItem {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "disposal_note_item_seq")
    @SequenceGenerator(name = "disposal_note_item_seq", sequenceName = "disposal_note_item_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "disposal_note_id", nullable = false)
    private Long disposalNoteId;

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

    @Column(name = "unit_cost_at_approval")
    private Long unitCostAtApproval;
}