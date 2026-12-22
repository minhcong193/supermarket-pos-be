package minhtc.vn.supermarketposbackend.repository;

import jakarta.persistence.LockModeType;
import minhtc.vn.supermarketposbackend.entity.WorkShift;
import minhtc.vn.supermarketposbackend.enums.WorkShiftStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface WorkShiftRepository extends JpaRepository<WorkShift, Long> {

    Optional<WorkShift> findFirstByEmployeeIdAndStatus(Long employeeId, WorkShiftStatus status);

    Optional<WorkShift> findFirstByEmployeeIdAndBranchIdAndStatus(Long employeeId, Long branchId, WorkShiftStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM WorkShift s WHERE s.id = :id")
    Optional<WorkShift> findByIdForUpdate(@Param("id") Long id);

    List<WorkShift> findAllByBranchIdInOrderByOpenedAtDesc(Collection<Long> branchIds);

    List<WorkShift> findAllByStatusAndOpenedAtBefore(WorkShiftStatus status, LocalDateTime threshold);

    List<WorkShift> findAllByBranchIdInAndStatusAndOpenedAtBefore(
            Collection<Long> branchIds, WorkShiftStatus status, LocalDateTime threshold);

    long countByBranchIdAndStatus(Long branchId, WorkShiftStatus status);
}