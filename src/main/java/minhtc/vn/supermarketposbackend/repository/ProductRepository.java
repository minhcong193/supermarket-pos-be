package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findBySkuIgnoreCase(String sku);

    boolean existsBySkuIgnoreCase(String sku);

    Optional<Product> findByNormalizedNameAndActiveTrue(String normalizedName);

    boolean existsByNormalizedNameAndActiveTrue(String normalizedName);

    List<Product> findAllByGroupId(Long groupId);

    long countByGroupId(Long groupId);

    List<Product> findAllByActiveTrue();

    @Query(
            value = "SELECT nextval('product_sku_seq')",
            nativeQuery = true
    )
    Long nextSkuSequence();
}
