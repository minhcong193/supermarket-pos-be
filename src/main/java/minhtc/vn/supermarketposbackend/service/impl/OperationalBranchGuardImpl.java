package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.enums.*;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.BranchOperationalGuard;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Triển khai thực cho BranchOperationalGuard (HT-04):
 * đếm ca đang mở, phiếu kho dở dang (phiếu nhập nháp, kiểm kê đang đếm, xuất hủy nháp/chờ duyệt) và đơn bán.
 */
@Component
@Primary
@RequiredArgsConstructor
public class OperationalBranchGuardImpl implements BranchOperationalGuard {

    private final WorkShiftRepository workShiftRepository;
    private final PurchaseReceiptRepository purchaseReceiptRepository;
    private final StocktakeRepository stocktakeRepository;
    private final DisposalNoteRepository disposalNoteRepository;
    private final SaleOrderRepository saleOrderRepository;

    @Override
    public long countOpenShifts(Long branchId) {
        return workShiftRepository.countByBranchIdAndStatus(branchId, WorkShiftStatus.OPEN);
    }

    @Override
    public long countPendingStockDocuments(Long branchId) {
        long draftPurchases = purchaseReceiptRepository.countByBranchIdAndStatus(branchId, PurchaseReceiptStatus.DRAFT);
        long countingStocktakes = stocktakeRepository.countByBranchIdAndStatus(branchId, StocktakeStatus.COUNTING);
        long openDisposals = disposalNoteRepository.countByBranchIdAndStatusIn(
                branchId, List.of(DisposalNoteStatus.DRAFT, DisposalNoteStatus.PENDING_APPROVAL));
        return draftPurchases + countingStocktakes + openDisposals;
    }

    @Override
    public boolean hasAnyCompletedOrder() {
        return saleOrderRepository.existsByStatus(SaleOrderStatus.COMPLETED)
                || saleOrderRepository.existsByStatus(SaleOrderStatus.PARTIALLY_RETURNED)
                || saleOrderRepository.existsByStatus(SaleOrderStatus.FULLY_RETURNED);
    }
}