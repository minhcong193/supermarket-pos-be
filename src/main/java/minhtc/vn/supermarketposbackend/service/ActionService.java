package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.ActionRequest;
import minhtc.vn.supermarketposbackend.dto.request.ActionUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.Action;

import java.util.List;

public interface ActionService {

    List<Action> findAll();

    Action findById(Long id);

    Action findByCode(String code);

    Action create(ActionRequest request);

    Action update(Long id, ActionUpdateRequest request);

    Action delete(Long id);
}
