package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.Unit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UnitRepository extends JpaRepository<Unit, Long> {

    Optional<Unit> findByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCase(String name);

    Optional<Unit> findByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCase(String code);

    List<Unit> findAllByActiveTrue();
}
