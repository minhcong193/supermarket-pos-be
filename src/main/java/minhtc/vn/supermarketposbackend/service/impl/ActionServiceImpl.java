package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.ActionRequest;
import minhtc.vn.supermarketposbackend.dto.request.ActionUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.Action;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.ActionRepository;
import minhtc.vn.supermarketposbackend.service.ActionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ActionServiceImpl implements ActionService {

    private final ActionRepository actionRepository;

    @Override
    public List<Action> findAll() {
        return actionRepository.findAll();
    }

    @Override
    public Action findById(Long id) {
        return actionRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_ACTION_ID));
    }

    @Override
    public Action findByCode(String code) {
        return actionRepository.findByCode(code)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_ACTION_CODE));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = Action.class)
    public Action create(ActionRequest request) {
        if (actionRepository.existsByCode(request.code())) {
            throw new CommonException(CommonErrorCode.DUPLICATE_ACTION);
        }

        return actionRepository.save(Action.builder()
                .code(request.code())
                .name(request.name())
                .description(request.description())
                .build());
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = Action.class, id = "#id")
    public Action update(Long id, ActionUpdateRequest request) {
        Action existing = findById(id);
        existing.setName(request.name());
        existing.setDescription(request.description());
        return actionRepository.save(existing);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = Action.class, id = "#id")
    public Action delete(Long id) {
        Action existing = findById(id);
        actionRepository.delete(existing);
        return existing;
    }
}
