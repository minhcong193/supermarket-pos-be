package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.enums.MovementReferenceType;
import minhtc.vn.supermarketposbackend.repository.InventoryMovementRepository;
import minhtc.vn.supermarketposbackend.service.BranchOperationalGuard;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnMissingBean(BranchOperationalGuard.class)
@RequiredArgsConstructor
public class DefaultBranchOperationalGuard implements BranchOperationalGuard {

    private final InventoryMovementRepository inventoryMovementRepository;

    @Override
    public long countOpenShifts(Long branchId) {
        return 0L;
    }

    @Override
    public long countPendingStockDocuments(Long branchId) {
        return 0L;
    }

    @Override
    public boolean hasAnyCompletedOrder() {
        return inventoryMovementRepository.existsByReferenceType(MovementReferenceType.SALE_ORDER);
    }
}