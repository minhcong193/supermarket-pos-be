package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.ReturnOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface ReturnOrderRepository extends JpaRepository<ReturnOrder, Long> {

    List<ReturnOrder> findAllByOriginalOrderIdOrderByCreatedAtDesc(Long originalOrderId);

    List<ReturnOrder> findAllByBranchIdInOrderByCreatedAtDesc(Collection<Long> branchIds);

    List<ReturnOrder> findAllByBranchIdInAndCreatedAtBetweenOrderByCreatedAtDesc(
            Collection<Long> branchIds, LocalDateTime from, LocalDateTime to);
}