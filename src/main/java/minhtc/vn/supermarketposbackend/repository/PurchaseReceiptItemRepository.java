package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.PurchaseReceiptItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PurchaseReceiptItemRepository extends JpaRepository<PurchaseReceiptItem, Long> {

    List<PurchaseReceiptItem> findAllByReceiptIdOrderByIdAsc(Long receiptId);

    void deleteAllByReceiptId(Long receiptId);
}