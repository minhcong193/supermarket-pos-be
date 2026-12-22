package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.ProductGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductGroupRepository extends JpaRepository<ProductGroup, Long> {

    Optional<ProductGroup> findByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCase(String code);

    List<ProductGroup> findAllByParentId(Long parentId);

    boolean existsByParentId(Long parentId);

    boolean existsByParentIdAndActiveTrue(Long parentId);

    List<ProductGroup> findAllByActiveTrue();
}
