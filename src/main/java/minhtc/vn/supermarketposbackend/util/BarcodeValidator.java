package minhtc.vn.supermarketposbackend.util;

import lombok.experimental.UtilityClass;

@UtilityClass
public class BarcodeValidator {

    public boolean hasValidCheckDigit(String barcode) {
        if (barcode == null || barcode.isBlank()) {
            return true;
        }
        String trimmed = barcode.trim();
        if (!trimmed.matches("^\\d+$")) {
            return true;
        }

        int len = trimmed.length();
        if (len != 8 && len != 12 && len != 13 && len != 14) {
            return true;
        }

        int sum = 0;
        for (int i = len - 2, posFromRight = 1; i >= 0; i--, posFromRight++) {
            int digit = trimmed.charAt(i) - '0';
            int weight = (posFromRight % 2 == 1) ? 3 : 1;
            sum += digit * weight;
        }

        int expectedCheckDigit = (10 - (sum % 10)) % 10;
        int actualCheckDigit = trimmed.charAt(len - 1) - '0';
        return expectedCheckDigit == actualCheckDigit;
    }
}
