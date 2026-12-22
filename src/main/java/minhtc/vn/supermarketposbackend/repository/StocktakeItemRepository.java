package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.StocktakeItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StocktakeItemRepository extends JpaRepository<StocktakeItem, Long> {

    List<StocktakeItem> findAllByStocktakeIdOrderByIdAsc(Long stocktakeId);

    void deleteAllByStocktakeId(Long stocktakeId);
}