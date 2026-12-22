package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.EmployeeBranch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EmployeeBranchRepository extends JpaRepository<EmployeeBranch, Long> {

    List<EmployeeBranch> findAllByEmployeeId(Long employeeId);

    List<EmployeeBranch> findAllByBranchId(Long branchId);

    Optional<EmployeeBranch> findByEmployeeIdAndBranchId(Long employeeId, Long branchId);

    boolean existsByEmployeeIdAndBranchId(Long employeeId, Long branchId);

    void deleteByEmployeeIdAndBranchId(Long employeeId, Long branchId);

    /**
     * Đếm số nhân viên đang hoạt động (active / invited) chỉ thuộc duy nhất chi nhánh này.
     * Dùng cho điều kiện ngừng hoạt động chi nhánh (HT-04).
     */
    @Query("""
            SELECT COUNT(DISTINCT eb.employeeId)
            FROM EmployeeBranch eb
            JOIN Employee e ON e.id = eb.employeeId
            WHERE eb.branchId = :branchId
              AND e.status IN ('active', 'invited')
              AND (
                  SELECT COUNT(eb2.id)
                  FROM EmployeeBranch eb2
                  JOIN Branch b2 ON b2.id = eb2.branchId
                  WHERE eb2.employeeId = eb.employeeId
                    AND b2.active = TRUE
              ) = 1
            """)
    long countExclusiveActiveEmployeesByBranchId(@Param("branchId") Long branchId);
}
