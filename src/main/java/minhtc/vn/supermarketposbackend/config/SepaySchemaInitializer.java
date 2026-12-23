package minhtc.vn.supermarketposbackend.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Đảm bảo bảng sepay_payment_intent luôn tồn tại kể cả khi DB PostgreSQL đã được khởi tạo trước đó.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SepaySchemaInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        try {
            jdbcTemplate.execute("""
                    CREATE SEQUENCE IF NOT EXISTS sepay_payment_intent_id_seq
                        AS BIGINT START WITH 1 INCREMENT BY 1 MINVALUE 1
                    """);
            jdbcTemplate.execute("""
                    CREATE TABLE IF NOT EXISTS sepay_payment_intent (
                        id                   BIGINT       NOT NULL DEFAULT nextval('sepay_payment_intent_id_seq'),
                        payment_code         VARCHAR(32)  NOT NULL,
                        idempotency_key      VARCHAR(100) NOT NULL,
                        branch_id            BIGINT       NOT NULL,
                        shift_id             BIGINT,
                        created_by_username  VARCHAR(100) NOT NULL,
                        expected_amount      BIGINT       NOT NULL,
                        amount_in            BIGINT,
                        status               VARCHAR(24)  NOT NULL DEFAULT 'PENDING',
                        qr_url               TEXT         NOT NULL,
                        order_payload_json   TEXT         NOT NULL,
                        sepay_transaction_id BIGINT,
                        reference_code       VARCHAR(100),
                        order_id             BIGINT,
                        error_message        TEXT,
                        expires_at           TIMESTAMP    NOT NULL,
                        paid_at              TIMESTAMP,
                        version              BIGINT       NOT NULL DEFAULT 0,
                        created_by           VARCHAR(100) NOT NULL,
                        created_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        updated_by           VARCHAR(100),
                        updated_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        CONSTRAINT pk_sepay_payment_intent PRIMARY KEY (id),
                        CONSTRAINT uq_sepay_intent_payment_code UNIQUE (payment_code),
                        CONSTRAINT uq_sepay_intent_idempotency_key UNIQUE (idempotency_key),
                        CONSTRAINT uq_sepay_intent_tx_id UNIQUE (sepay_transaction_id),
                        CONSTRAINT chk_sepay_intent_status CHECK (status IN ('PENDING', 'PROCESSING', 'PAID', 'FAILED', 'EXPIRED', 'CANCELLED'))
                    )
                    """);
            jdbcTemplate.execute("""
                    CREATE INDEX IF NOT EXISTS idx_sepay_intent_status_expires
                        ON sepay_payment_intent (status, expires_at)
                    """);
        } catch (Exception ex) {
            log.warn("Không thể tự khởi tạo schema sepay_payment_intent (bỏ qua nếu đang chạy test/H2): {}", ex.getMessage());
        }
    }
}
