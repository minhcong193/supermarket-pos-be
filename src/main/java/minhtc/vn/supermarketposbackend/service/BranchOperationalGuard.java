package minhtc.vn.supermarketposbackend.service;

public interface BranchOperationalGuard {

    long countOpenShifts(Long branchId);

    long countPendingStockDocuments(Long branchId);

    boolean hasAnyCompletedOrder();
}