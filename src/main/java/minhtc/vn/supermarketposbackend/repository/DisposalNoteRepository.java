package minhtc.vn.supermarketposbackend.repository;

import jakarta.persistence.LockModeType;
import minhtc.vn.supermarketposbackend.entity.DisposalNote;
import minhtc.vn.supermarketposbackend.enums.DisposalNoteStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DisposalNoteRepository extends JpaRepository<DisposalNote, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DisposalNote d WHERE d.id = :id")
    Optional<DisposalNote> findByIdForUpdate(@Param("id") Long id);

    List<DisposalNote> findAllByBranchIdInOrderByCreatedAtDesc(Collection<Long> branchIds);

    long countByBranchIdAndStatusIn(Long branchId, Collection<DisposalNoteStatus> statuses);
}