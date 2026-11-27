package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.ProductUnitInventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ProductUnitInventoryRepository extends JpaRepository<ProductUnitInventory, Long> {

    Optional<ProductUnitInventory> findByProductUnitId(Long productUnitId);

    boolean existsByProductUnitId(Long productUnitId);

    void deleteByProductUnitId(Long productUnitId);
}
