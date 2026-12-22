package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.SaleOrderPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SaleOrderPaymentRepository extends JpaRepository<SaleOrderPayment, Long> {

    List<SaleOrderPayment> findAllByOrderIdOrderByIdAsc(Long orderId);
}