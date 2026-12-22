package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.ProductInventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProductInventoryRepository extends JpaRepository<ProductInventory, Long> {

    Optional<ProductInventory> findByProductId(Long productId);

    Optional<ProductInventory> findByProductIdAndBranchId(Long productId, Long branchId);

    List<ProductInventory> findAllByProductId(Long productId);

    List<ProductInventory> findAllByBranchId(Long branchId);

    List<ProductInventory> findAllByProductIdInAndBranchId(List<Long> productIds, Long branchId);

    boolean existsByProductId(Long productId);

    boolean existsByProductIdAndBranchId(Long productId, Long branchId);

    boolean existsByQuantityOnHandGreaterThan(BigDecimal quantity);

    void deleteByProductId(Long productId);

    /**
     * Đếm số sản phẩm còn tồn (quantity_on_hand != 0) tại chi nhánh.
     * Dùng kiểm tra điều kiện ngừng chi nhánh (HT-04: "Còn 12 sản phẩm có tồn").
     */
    @Query("""
            SELECT COUNT(pi.id)
            FROM ProductInventory pi
            WHERE pi.branchId = :branchId
              AND pi.quantityOnHand <> 0
            """)
    long countProductsWithNonZeroStockByBranchId(@Param("branchId") Long branchId);
}
