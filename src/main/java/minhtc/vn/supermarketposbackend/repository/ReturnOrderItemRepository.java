package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.ReturnOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ReturnOrderItemRepository extends JpaRepository<ReturnOrderItem, Long> {

    List<ReturnOrderItem> findAllByReturnOrderIdOrderByIdAsc(Long returnOrderId);

    List<ReturnOrderItem> findAllByReturnOrderIdIn(Collection<Long> returnOrderIds);
}