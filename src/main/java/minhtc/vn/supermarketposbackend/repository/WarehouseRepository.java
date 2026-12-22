package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.Warehouse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface WarehouseRepository extends JpaRepository<Warehouse, Long> {

    Optional<Warehouse> findByBranchId(Long branchId);

    boolean existsByBranchId(Long branchId);
}
