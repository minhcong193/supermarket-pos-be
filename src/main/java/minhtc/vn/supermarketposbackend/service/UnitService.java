package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.UnitCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.UnitUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.Unit;

import java.util.List;

public interface UnitService {

    List<Unit> findAll();

    Unit findById(Long id);

    Unit create(UnitCreateRequest request);

    Unit update(Long id, UnitUpdateRequest request);

    Unit delete(Long id);
}
