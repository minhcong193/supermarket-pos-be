package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.Branch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BranchRepository extends JpaRepository<Branch, Long> {

    Optional<Branch> findByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCase(String name);

    Optional<Branch> findByCodeIgnoreCase(String code);

    Optional<Branch> findFirstByIsDefaultTrueOrderByIdAsc();

    Optional<Branch> findFirstByActiveTrueOrderByIdAsc();

    List<Branch> findAllByActiveTrueOrderByIdAsc();

    long countByActiveTrue();

    @Query(value = "SELECT nextval('branch_code_seq')", nativeQuery = true)
    Long nextBranchCodeSequence();
}
