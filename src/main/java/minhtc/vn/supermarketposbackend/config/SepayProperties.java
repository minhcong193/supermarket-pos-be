package minhtc.vn.supermarketposbackend.config;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app.sepay")
@Getter
@Setter
@Slf4j
public class SepayProperties {

    /** Mã/tên ngân hàng trên SePay (VD: MB, VCB, ACB, TPBank, VietinBank...) */
    private String bankCode = "";

    /** Số tài khoản hoặc VA đã liên kết trên SePay */
    private String accountNumber = "";

    /** Tên chủ tài khoản hiển thị trên modal QR */
    private String accountName = "";

    /** API Key xác thực Webhook từ SePay (header: Authorization: Apikey <key>) */
    private String webhookApiKey = "";

    /** Tiền tố nội dung chuyển khoản (mặc định: POS) */
    private String codePrefix = "POS";

    /** Template ảnh VietQR từ qr.sepay.vn (compact | qronly | standee) */
    private String qrTemplate = "compact";

    /** Thời hạn hiệu lực của mỗi mã QR tính bằng phút */
    private int intentTtlMinutes = 10;

    public boolean isQrConfigured() {
        log.info("bankcode: {}; accountNumber: {}", bankCode, accountNumber);
        return bankCode != null && !bankCode.isBlank()
                && accountNumber != null && !accountNumber.isBlank();
    }

    public String normalizedPrefix() {
        if (codePrefix == null) {
            return "POS";
        }
        String cleaned = codePrefix.trim().replaceAll("[^A-Za-z0-9]", "").toUpperCase();
        return cleaned.isEmpty() ? "POS" : cleaned;
    }
}
