package minhtc.vn.supermarketposbackend.util;

import lombok.experimental.UtilityClass;

import java.text.Normalizer;
import java.util.Locale;

@UtilityClass
public class StringUtils {
    public String normalizeProductName(String value) {
        if (value == null) {
            return null;
        }

        String normalized = Normalizer.normalize(
                value,
                Normalizer.Form.NFD
        );

        // Xóa dấu Unicode
        normalized = normalized.replaceAll("\\p{M}+", "");

        // Java không tách chữ đ thành d bằng NFD
        normalized = normalized
                .replace('đ', 'd')
                .replace('Đ', 'D');

        // Chuyển thành chữ thường
        normalized = normalized.toLowerCase(Locale.ROOT);

        // Gom nhiều khoảng trắng thành một
        normalized = normalized.replaceAll("\\s+", " ");

        return normalized.trim();
    }

    public String normalizeFileName(String fileName) {
        return fileName.replaceAll("[^a-zA-Z0-9-_]", "_");
    }
}
