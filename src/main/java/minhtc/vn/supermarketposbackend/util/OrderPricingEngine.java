package minhtc.vn.supermarketposbackend.util;

import lombok.experimental.UtilityClass;
import minhtc.vn.supermarketposbackend.enums.DiscountType;
import minhtc.vn.supermarketposbackend.enums.VatMode;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.*;

/**
 * SRS-LG-PQ v1.0 — Mục 7: Logic tính tiền đơn hàng (8 bước chuẩn POS & Server).
 */
@UtilityClass
public class OrderPricingEngine {

    public record LineInput(
            BigDecimal quantity,
            long unitPrice,
            DiscountType discountType,
            long discountValue,
            int taxRate
    ) {
    }

    public record LineCalculation(
            long lineGross,
            long lineDiscountAmount,
            long lineNetBeforeOrderDiscount,
            long allocatedOrderDiscount,
            long lineAfterAllocation,
            int taxRate,
            long taxAmount,
            long lineRefundableTotal
    ) {
    }

    public record OrderCalculation(
            List<LineCalculation> lines,
            long subtotal,
            long orderDiscountAmount,
            long totalTax,
            long totalBeforeRounding,
            int roundingUnit,
            long roundingAmount,
            String roundingLabel,
            long totalPayable
    ) {
    }

    public OrderCalculation calculate(
            List<LineInput> inputs,
            DiscountType orderDiscountType,
            long orderDiscountValue,
            VatMode vatMode,
            int roundingUnit
    ) {
        if (inputs == null || inputs.isEmpty()) {
            throw new CommonException(CommonErrorCode.BAD_REQUEST);
        }

        VatMode effectiveVat = vatMode != null ? vatMode : VatMode.NOT_APPLICABLE;

        // Bước 2, 3, 4: thành tiền dòng, giảm giá dòng, tạm tính
        List<Long> grossList = new ArrayList<>(inputs.size());
        List<Long> lineDiscountList = new ArrayList<>(inputs.size());
        List<Long> netList = new ArrayList<>(inputs.size());
        long subtotal = 0L;

        for (LineInput line : inputs) {
            if (line.quantity() == null || line.quantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new CommonException(CommonErrorCode.QUANTITY_POSITIVE);
            }
            if (line.unitPrice() < 0) {
                throw new CommonException(CommonErrorCode.BAD_REQUEST);
            }
            long lineGross = line.quantity()
                    .multiply(BigDecimal.valueOf(line.unitPrice()))
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact();

            long lineDiscount = computeDiscount(lineGross, line.discountType(), line.discountValue());
            long lineNet = lineGross - lineDiscount;

            grossList.add(lineGross);
            lineDiscountList.add(lineDiscount);
            netList.add(lineNet);
            subtotal += lineNet;
        }

        // Bước 5: giảm giá đơn & phân bổ về từng dòng (Mục 7.2 - Largest Remainder Method)
        long orderDiscountAmount = computeDiscount(subtotal, orderDiscountType, orderDiscountValue);
        List<Long> allocatedDiscounts = allocateProportional(orderDiscountAmount, netList);

        // Bước 6 & 7: thuế GTGT theo dòng sau phân bổ & tổng trước làm tròn
        List<LineCalculation> lineCalcs = new ArrayList<>(inputs.size());
        long totalTax = 0L;

        for (int i = 0; i < inputs.size(); i++) {
            long lineAfterAlloc = netList.get(i) - allocatedDiscounts.get(i);
            int taxRate = Math.max(0, inputs.get(i).taxRate());
            long taxAmount = computeLineVat(lineAfterAlloc, taxRate, effectiveVat);
            totalTax += taxAmount;

            long refundableTotal = lineAfterAlloc + (effectiveVat == VatMode.EXCLUDED ? taxAmount : 0L);

            lineCalcs.add(new LineCalculation(
                    grossList.get(i),
                    lineDiscountList.get(i),
                    netList.get(i),
                    allocatedDiscounts.get(i),
                    lineAfterAlloc,
                    taxRate,
                    taxAmount,
                    refundableTotal
            ));
        }

        long totalBeforeRounding = subtotal - orderDiscountAmount
                + (effectiveVat == VatMode.EXCLUDED ? totalTax : 0L);

        // Bước 8: làm tròn tổng đơn tới bội số gần nhất, đúng giữa làm tròn lên
        RoundingCalculator.RoundingResult rounding = RoundingCalculator.calculate(totalBeforeRounding, roundingUnit);

        return new OrderCalculation(
                lineCalcs,
                subtotal,
                orderDiscountAmount,
                totalTax,
                totalBeforeRounding,
                rounding.roundingUnit(),
                rounding.roundingAmount(),
                rounding.roundingLabel(),
                rounding.roundedTotal()
        );
    }

    public long computeDiscount(long baseAmount, DiscountType type, long value) {
        if (type == null || value == 0) {
            return 0L;
        }
        if (value < 0) {
            throw new CommonException(CommonErrorCode.BAD_REQUEST);
        }
        if (type == DiscountType.PERCENT) {
            if (value > 100) {
                throw CommonException.withDetails(CommonErrorCode.DISCOUNT_EXCEEDS, Map.of("max", 100));
            }
            return BigDecimal.valueOf(baseAmount)
                    .multiply(BigDecimal.valueOf(value))
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                    .longValueExact();
        }
        // AMOUNT
        if (value > baseAmount) {
            throw CommonException.withDetails(CommonErrorCode.DISCOUNT_EXCEEDS, Map.of("max", baseAmount));
        }
        return value;
    }

    /**
     * Mục 7.2: Phân bổ giảm giá đơn (hoặc chiết khấu phiếu nhập) theo tỷ lệ giá trị dòng.
     * Phần lẻ dưới 1 đồng dồn cho các dòng có phần thập phân lớn nhất để tổng phân bổ = đúng totalAmount.
     */
    public List<Long> allocateProportional(long totalAmount, List<Long> weights) {
        int n = weights.size();
        Long[] result = new Long[n];
        Arrays.fill(result, 0L);

        if (totalAmount <= 0 || n == 0) {
            return Arrays.asList(result);
        }

        long totalWeight = weights.stream().mapToLong(Long::longValue).sum();
        if (totalWeight <= 0) {
            return Arrays.asList(result);
        }

        BigInteger totalBi = BigInteger.valueOf(totalAmount);
        BigInteger weightSumBi = BigInteger.valueOf(totalWeight);

        long assignedSum = 0L;
        List<int[]> remainders = new ArrayList<>(n);
        BigInteger[] exactRemainders = new BigInteger[n];

        for (int i = 0; i < n; i++) {
            BigInteger numerator = totalBi.multiply(BigInteger.valueOf(weights.get(i)));
            BigInteger[] divRem = numerator.divideAndRemainder(weightSumBi);
            long floorVal = divRem[0].longValueExact();
            result[i] = floorVal;
            exactRemainders[i] = divRem[1];
            assignedSum += floorVal;
            remainders.add(new int[]{i});
        }

        long leftover = totalAmount - assignedSum;
        if (leftover > 0) {
            remainders.sort((a, b) -> {
                int cmp = exactRemainders[b[0]].compareTo(exactRemainders[a[0]]);
                return cmp != 0 ? cmp : Integer.compare(a[0], b[0]);
            });
            for (int k = 0; k < leftover && k < n; k++) {
                int idx = remainders.get(k)[0];
                result[idx] = result[idx] + 1L;
            }
        }

        return Arrays.asList(result);
    }

    /**
     * Mục 7.3: Tính thuế GTGT làm tròn tới đồng theo từng dòng.
     */
    public long computeLineVat(long lineAfterAllocation, int taxRate, VatMode vatMode) {
        if (lineAfterAllocation <= 0 || taxRate <= 0 || vatMode == null || vatMode == VatMode.NOT_APPLICABLE) {
            return 0L;
        }
        BigDecimal value = BigDecimal.valueOf(lineAfterAllocation);
        BigDecimal rate = BigDecimal.valueOf(taxRate);
        if (vatMode == VatMode.INCLUDED) {
            return value.multiply(rate)
                    .divide(BigDecimal.valueOf(100L + taxRate), 0, RoundingMode.HALF_UP)
                    .longValueExact();
        }
        // EXCLUDED
        return value.multiply(rate)
                .divide(BigDecimal.valueOf(100L), 0, RoundingMode.HALF_UP)
                .longValueExact();
    }
}