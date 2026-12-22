package minhtc.vn.supermarketposbackend.util;

import lombok.experimental.UtilityClass;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.StringJoiner;

@UtilityClass
public class StockFormatUtils {

    public record UnitDescriptor(String unitName, int conversionRate, boolean baseUnit) {
    }

    /**
     * Format tồn kho theo quy ước HH-03:
     * - 52 Lon (Thùng 24) -> "52 Lon (= 2 Thùng 4 Lon)"
     * - 58 Lon (Thùng 24, Lốc 6) -> "58 Lon (= 2 Thùng 1 Lốc 4 Lon)"
     */
    public String formatStockBreakdown(BigDecimal baseQuantity, List<UnitDescriptor> activeUnits) {
        BigDecimal qty = baseQuantity != null ? baseQuantity : BigDecimal.ZERO;
        if (activeUnits == null || activeUnits.isEmpty()) {
            return formatQuantity(qty);
        }

        UnitDescriptor baseUnit = activeUnits.stream()
                .filter(u -> u.baseUnit() || u.conversionRate() == 1)
                .findFirst()
                .orElse(activeUnits.getFirst());

        String baseText = formatQuantity(qty) + " " + baseUnit.unitName();

        List<UnitDescriptor> largerUnits = activeUnits.stream()
                .filter(u -> u.conversionRate() > 1)
                .sorted(Comparator.comparingInt(UnitDescriptor::conversionRate).reversed())
                .toList();

        if (largerUnits.isEmpty() || qty.compareTo(BigDecimal.ZERO) == 0) {
            return baseText;
        }

        boolean negative = qty.compareTo(BigDecimal.ZERO) < 0;
        BigDecimal remaining = qty.abs();

        StringJoiner breakdown = new StringJoiner(" ");
        boolean usedAnyLarger = false;

        for (UnitDescriptor unit : largerUnits) {
            BigDecimal rate = BigDecimal.valueOf(unit.conversionRate());
            BigDecimal count = remaining.divide(rate, 0, RoundingMode.DOWN);
            if (count.compareTo(BigDecimal.ZERO) > 0) {
                breakdown.add(formatQuantity(count) + " " + unit.unitName());
                remaining = remaining.subtract(count.multiply(rate));
                usedAnyLarger = true;
            }
        }

        if (!usedAnyLarger) {
            return baseText;
        }

        if (remaining.compareTo(BigDecimal.ZERO) > 0) {
            breakdown.add(formatQuantity(remaining) + " " + baseUnit.unitName());
        }

        String prefix = negative ? "-" : "";
        return baseText + " (= " + prefix + breakdown + ")";
    }

    /**
     * Format dòng hóa đơn theo đơn vị đã bán (HH-03):
     * Ví dụ: "2 Thùng × 220.000"
     */
    public String formatInvoiceLine(BigDecimal quantity, String unitName, Long salePrice) {
        String qtyText = formatQuantity(quantity != null ? quantity : BigDecimal.ZERO);
        String priceText = RoundingCalculator.formatVndNumber(salePrice != null ? salePrice : 0L);
        return qtyText + " " + unitName + " × " + priceText;
    }

    /**
     * Format thông báo thiếu tồn (HH-03):
     * Ví dụ: "Chỉ còn 20 Lon, không đủ 1 Thùng (24 Lon)"
     */
    public String formatInsufficientStockMessage(
            BigDecimal availableBaseQty,
            String baseUnitName,
            BigDecimal requestedQty,
            String requestedUnitName,
            BigDecimal requiredBaseQty
    ) {
        return "Chỉ còn " + formatQuantity(availableBaseQty) + " " + baseUnitName
                + ", không đủ " + formatQuantity(requestedQty) + " " + requestedUnitName
                + " (" + formatQuantity(requiredBaseQty) + " " + baseUnitName + ")";
    }

    public String formatQuantity(BigDecimal value) {
        if (value == null) {
            return "0";
        }
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() < 0) {
            stripped = stripped.setScale(0, RoundingMode.UNNECESSARY);
        }
        return stripped.toPlainString();
    }

    public boolean isWholeNumber(BigDecimal value) {
        if (value == null) {
            return false;
        }
        return value.stripTrailingZeros().scale() <= 0;
    }
}
