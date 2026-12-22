package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.DisposalNoteItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface DisposalNoteItemRepository extends JpaRepository<DisposalNoteItem, Long> {

    List<DisposalNoteItem> findAllByDisposalNoteIdOrderByIdAsc(Long disposalNoteId);

    void deleteAllByDisposalNoteId(Long disposalNoteId);

    /**
     * Mục 8.1: Tồn giữ = tổng số lượng trên các phiếu xuất hủy đang ở trạng thái Chờ duyệt.
     */
    @Query("""
            SELECT COALESCE(SUM(i.baseQuantity), 0)
            FROM DisposalNoteItem i
            JOIN DisposalNote d ON d.id = i.disposalNoteId
            WHERE d.branchId = :branchId
              AND i.productId = :productId
              AND d.status = minhtc.vn.supermarketposbackend.enums.DisposalNoteStatus.PENDING_APPROVAL
            """)
    BigDecimal sumPendingReservedQuantity(@Param("branchId") Long branchId, @Param("productId") Long productId);

    @Query("""
            SELECT i.productId, COALESCE(SUM(i.baseQuantity), 0)
            FROM DisposalNoteItem i
            JOIN DisposalNote d ON d.id = i.disposalNoteId
            WHERE d.branchId = :branchId
              AND d.status = minhtc.vn.supermarketposbackend.enums.DisposalNoteStatus.PENDING_APPROVAL
            GROUP BY i.productId
            """)
    List<Object[]> sumPendingReservedQuantitiesByBranch(@Param("branchId") Long branchId);
}