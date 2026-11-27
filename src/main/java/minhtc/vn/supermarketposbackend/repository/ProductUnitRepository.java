package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.ProductUnit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductUnitRepository extends JpaRepository<ProductUnit, Long> {

    List<ProductUnit> findAllByProductId(Long productId);

    List<ProductUnit> findAllByProductIdAndActiveTrue(Long productId);

    List<ProductUnit> findAllByUnitId(Long unitId);

    Optional<ProductUnit> findByBarcode(String barcode);

    boolean existsByBarcode(String barcode);

    Optional<ProductUnit> findByProductIdAndUnitIdAndActiveTrue(Long productId, Long unitId);

    boolean existsByProductIdAndUnitIdAndActiveTrue(Long productId, Long unitId);

    Optional<ProductUnit> findByProductIdAndIsBaseUnitTrueAndActiveTrue(Long productId);

    Optional<ProductUnit> findByProductIdAndIsDefaultSaleTrueAndActiveTrue(Long productId);

    Optional<ProductUnit> findByProductIdAndIsDefaultStockInUnitTrueAndActiveTrue(Long productId);
}
