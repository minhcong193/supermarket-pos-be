package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.SaleOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface SaleOrderItemRepository extends JpaRepository<SaleOrderItem, Long> {

    List<SaleOrderItem> findAllByOrderIdOrderByIdAsc(Long orderId);

    List<SaleOrderItem> findAllByOrderIdIn(Collection<Long> orderIds);
}