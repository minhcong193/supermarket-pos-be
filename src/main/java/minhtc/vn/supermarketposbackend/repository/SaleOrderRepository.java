package minhtc.vn.supermarketposbackend.repository;

import jakarta.persistence.LockModeType;
import minhtc.vn.supermarketposbackend.entity.SaleOrder;
import minhtc.vn.supermarketposbackend.enums.SaleOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface SaleOrderRepository extends JpaRepository<SaleOrder, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM SaleOrder o WHERE o.id = :id")
    Optional<SaleOrder> findByIdForUpdate(@Param("id") Long id);

    Optional<SaleOrder> findByCodeIgnoreCase(String code);

    Optional<SaleOrder> findByBranchIdAndCodeIgnoreCase(Long branchId, String code);

    List<SaleOrder> findAllByBranchIdInOrderBySoldAtDesc(Collection<Long> branchIds);

    List<SaleOrder> findAllByBranchIdInAndSoldAtBetweenOrderBySoldAtDesc(
            Collection<Long> branchIds, LocalDateTime from, LocalDateTime to);

    boolean existsByStatus(SaleOrderStatus status);
}