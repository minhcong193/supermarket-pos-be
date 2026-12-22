package minhtc.vn.supermarketposbackend.util;

import lombok.experimental.UtilityClass;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Set;

@UtilityClass
public class RoundingCalculator {

    public static final Set<Integer> ALLOWED_ROUNDING_UNITS = Set.of(0, 100, 500, 1000);

    public record RoundingResult(
            long originalTotal,
            int roundingUnit,
            long roundedTotal,
            long roundingAmount,
            String roundingLabel
    ) {
    }

    public boolean isAllowedRoundingUnit(Integer roundingUnit) {
        return roundingUnit != null && ALLOWED_ROUNDING_UNITS.contains(roundingUnit);
    }

    public RoundingResult calculate(long originalTotal, int roundingUnit) {
        if (roundingUnit <= 0) {
            return new RoundingResult(originalTotal, 0, originalTotal, 0L, formatRoundingLabel(0L));
        }

        long roundedTotal;
        if (originalTotal >= 0) {
            long remainder = originalTotal % roundingUnit;
            long half = roundingUnit / 2;
            if (remainder >= half) {
                roundedTotal = originalTotal + (roundingUnit - remainder);
            } else {
                roundedTotal = originalTotal - remainder;
            }
        } else {
            long abs = Math.abs(originalTotal);
            long remainder = abs % roundingUnit;
            long half = roundingUnit / 2;
            if (remainder > half) {
                roundedTotal = -(abs + (roundingUnit - remainder));
            } else {
                roundedTotal = -(abs - remainder);
            }
        }

        long diff = roundedTotal - originalTotal;
        return new RoundingResult(originalTotal, roundingUnit, roundedTotal, diff, formatRoundingLabel(diff));
    }

    public String formatRoundingLabel(long roundingAmount) {
        if (roundingAmount > 0) {
            return "Làm tròn +" + formatVndNumber(roundingAmount) + " đ";
        }
        if (roundingAmount < 0) {
            return "Làm tròn -" + formatVndNumber(Math.abs(roundingAmount)) + " đ";
        }
        return "Làm tròn 0 đ";
    }

    public String formatVndNumber(long amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.of("vi", "VN"));
        symbols.setGroupingSeparator('.');
        DecimalFormat df = new DecimalFormat("#,###", symbols);
        return df.format(amount);
    }
}
