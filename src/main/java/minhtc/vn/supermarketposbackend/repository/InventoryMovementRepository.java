package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.InventoryMovement;
import minhtc.vn.supermarketposbackend.enums.MovementReferenceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, Long> {

    List<InventoryMovement> findAllByProductIdOrderByCreatedAtDesc(Long productId);

    List<InventoryMovement> findAllByProductIdAndBranchIdOrderByCreatedAtDesc(Long productId, Long branchId);

    boolean existsByReferenceType(MovementReferenceType referenceType);

    /**
     * Sản phẩm đã có giao dịch nghiệp vụ (hóa đơn, nhập hàng, trả hàng, kiểm kê, xuất hủy...)
     * Không tính khai báo tồn đầu kỳ (OPENING_BALANCE).
     */
    @Query("""
            SELECT COUNT(m.id) > 0
            FROM InventoryMovement m
            WHERE m.productId = :productId
              AND m.referenceType <> minhtc.vn.supermarketposbackend.enums.MovementReferenceType.OPENING_BALANCE
            """)
    boolean existsBusinessTransactionByProductId(@Param("productId") Long productId);

    /**
     * Đơn vị quy đổi đã có giao dịch nghiệp vụ -> không đổi được tỷ lệ, không xóa hẳn được (HH-03).
     */
    @Query("""
            SELECT COUNT(m.id) > 0
            FROM InventoryMovement m
            WHERE m.productUnitId = :productUnitId
              AND m.referenceType <> minhtc.vn.supermarketposbackend.enums.MovementReferenceType.OPENING_BALANCE
            """)
    boolean existsBusinessTransactionByProductUnitId(@Param("productUnitId") Long productUnitId);

    void deleteAllByProductId(Long productId);

    void deleteAllByProductUnitId(Long productUnitId);
}
