package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.Action;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ActionRepository extends JpaRepository<Action, Long> {

    Optional<Action> findByCode(String code);

    boolean existsByCode(String code);
}
