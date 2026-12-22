package minhtc.vn.supermarketposbackend.repository;

import jakarta.persistence.LockModeType;
import minhtc.vn.supermarketposbackend.entity.PurchaseReceipt;
import minhtc.vn.supermarketposbackend.enums.PurchaseReceiptStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface PurchaseReceiptRepository extends JpaRepository<PurchaseReceipt, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PurchaseReceipt p WHERE p.id = :id")
    Optional<PurchaseReceipt> findByIdForUpdate(@Param("id") Long id);

    List<PurchaseReceipt> findAllByBranchIdInOrderByCreatedAtDesc(Collection<Long> branchIds);

    long countByBranchIdAndStatus(Long branchId, PurchaseReceiptStatus status);
}