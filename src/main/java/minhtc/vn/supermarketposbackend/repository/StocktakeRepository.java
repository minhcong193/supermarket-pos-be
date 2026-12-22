package minhtc.vn.supermarketposbackend.repository;

import jakarta.persistence.LockModeType;
import minhtc.vn.supermarketposbackend.entity.Stocktake;
import minhtc.vn.supermarketposbackend.enums.StocktakeStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface StocktakeRepository extends JpaRepository<Stocktake, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Stocktake s WHERE s.id = :id")
    Optional<Stocktake> findByIdForUpdate(@Param("id") Long id);

    List<Stocktake> findAllByBranchIdInOrderByCreatedAtDesc(Collection<Long> branchIds);

    long countByBranchIdAndStatus(Long branchId, StocktakeStatus status);
}