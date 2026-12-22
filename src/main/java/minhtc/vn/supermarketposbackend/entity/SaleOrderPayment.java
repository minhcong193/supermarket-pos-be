package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import lombok.*;
import minhtc.vn.supermarketposbackend.enums.PaymentMethod;

@Entity
@Table(name = "sale_order_payment")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SaleOrderPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sale_order_payment_seq")
    @SequenceGenerator(name = "sale_order_payment_seq", sequenceName = "sale_order_payment_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "method", nullable = false, length = 30)
    private PaymentMethod method;

    @Column(name = "amount", nullable = false)
    private Long amount;

    @Column(name = "reference", length = 100)
    private String reference;
}