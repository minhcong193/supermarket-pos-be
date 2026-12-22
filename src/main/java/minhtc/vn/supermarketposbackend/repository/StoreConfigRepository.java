package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.StoreConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface StoreConfigRepository extends JpaRepository<StoreConfig, Long> {

    Optional<StoreConfig> findFirstByOrderByIdAsc();
}
