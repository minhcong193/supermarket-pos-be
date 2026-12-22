package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.repository.DisposalNoteItemRepository;
import minhtc.vn.supermarketposbackend.service.ReservedStockProvider;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class DisposalReservedStockProvider implements ReservedStockProvider {

    private final DisposalNoteItemRepository disposalNoteItemRepository;

    @Override
    public BigDecimal getReservedQuantity(Long branchId, Long productId) {
        BigDecimal sum = disposalNoteItemRepository.sumPendingReservedQuantity(branchId, productId);
        return sum != null ? sum : BigDecimal.ZERO;
    }

    @Override
    public Map<Long, BigDecimal> getReservedQuantitiesByBranch(Long branchId) {
        List<Object[]> rows = disposalNoteItemRepository.sumPendingReservedQuantitiesByBranch(branchId);
        Map<Long, BigDecimal> map = new HashMap<>();
        for (Object[] row : rows) {
            Long productId = (Long) row[0];
            BigDecimal qty = (BigDecimal) row[1];
            map.put(productId, qty != null ? qty : BigDecimal.ZERO);
        }
        return map;
    }
}