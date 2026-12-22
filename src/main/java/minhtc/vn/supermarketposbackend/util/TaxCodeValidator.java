package minhtc.vn.supermarketposbackend.util;

import lombok.experimental.UtilityClass;

import java.util.regex.Pattern;

@UtilityClass
public class TaxCodeValidator {

    private static final Pattern TAX_CODE_PATTERN = Pattern.compile("^(\\d{10}(-\\d{3})?|\\d{12})$");

    public boolean isValid(String taxCode) {
        if (taxCode == null || taxCode.isBlank()) {
            return true;
        }
        return TAX_CODE_PATTERN.matcher(taxCode.trim()).matches();
    }

    public String normalize(String taxCode) {
        if (taxCode == null || taxCode.isBlank()) {
            return null;
        }
        return taxCode.trim();
    }
}
