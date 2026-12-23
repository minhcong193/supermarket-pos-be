package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import lombok.*;
import minhtc.vn.supermarketposbackend.enums.SepayPaymentStatus;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "sepay_payment_intent",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_sepay_intent_payment_code", columnNames = {"payment_code"}),
                @UniqueConstraint(name = "uq_sepay_intent_idempotency_key", columnNames = {"idempotency_key"}),
                @UniqueConstraint(name = "uq_sepay_intent_tx_id", columnNames = {"sepay_transaction_id"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SepayPaymentIntent extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sepay_payment_intent_seq")
    @SequenceGenerator(
            name = "sepay_payment_intent_seq",
            sequenceName = "sepay_payment_intent_id_seq",
            allocationSize = 1
    )
    private Long id;

    @Column(name = "payment_code", nullable = false, length = 32)
    private String paymentCode;

    @Column(name = "idempotency_key", nullable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "shift_id")
    private Long shiftId;

    @Column(name = "created_by_username", nullable = false, length = 100)
    private String createdByUsername;

    @Column(name = "expected_amount", nullable = false)
    private Long expectedAmount;

    @Column(name = "amount_in")
    private Long amountIn;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    @Builder.Default
    private SepayPaymentStatus status = SepayPaymentStatus.PENDING;

    @Column(name = "qr_url", nullable = false, columnDefinition = "TEXT")
    private String qrUrl;

    @Column(name = "order_payload_json", nullable = false, columnDefinition = "TEXT")
    private String orderPayloadJson;

    @Column(name = "sepay_transaction_id")
    private Long sepayTransactionId;

    @Column(name = "reference_code", length = 100)
    private String referenceCode;

    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
