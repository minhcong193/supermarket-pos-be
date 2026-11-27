package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.UnitCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.UnitUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.Unit;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.UnitRepository;
import minhtc.vn.supermarketposbackend.service.UnitService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UnitServiceImpl implements UnitService {

    private final UnitRepository unitRepository;

    @Override
    public List<Unit> findAll() {
        return unitRepository.findAll();
    }

    @Override
    public Unit findById(Long id) {
        return unitRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_UNIT_ID));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = Unit.class)
    public Unit create(UnitCreateRequest request) {
        unitRepository.findByCodeIgnoreCase(request.code().trim())
                .ifPresent(u -> {
                    throw new CommonException(CommonErrorCode.DUPLICATE_UNIT_CODE);
                });

        unitRepository.findByNameIgnoreCase(request.name().trim())
                .ifPresent(u -> {
                    throw new CommonException(CommonErrorCode.DUPLICATE_UNIT_NAME);
                });

        return unitRepository.save(Unit.builder()
                .name(request.name().trim())
                .code(request.code().trim())
                .description(request.description())
                .active(true)
                .build());
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = Unit.class, id = "#id")
    public Unit update(Long id, UnitUpdateRequest request) {
        Unit existing = findById(id);

        if (!existing.getName().equalsIgnoreCase(request.name().trim())) {
            unitRepository.findByNameIgnoreCase(request.name().trim())
                    .ifPresent(u -> {
                        throw new CommonException(CommonErrorCode.DUPLICATE_UNIT_NAME);
                    });
        }

        existing.setName(request.name().trim());
        existing.setDescription(request.description());
        if (request.active() != null) {
            existing.setActive(request.active());
        }

        return unitRepository.save(existing);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = Unit.class, id = "#id")
    public Unit delete(Long id) {
        Unit existing = findById(id);
        existing.setActive(false);
        return unitRepository.save(existing);
    }
}
