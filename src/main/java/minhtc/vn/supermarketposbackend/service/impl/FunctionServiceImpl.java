package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.FunctionRequest;
import minhtc.vn.supermarketposbackend.dto.request.FunctionUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.Function;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.FunctionRepository;
import minhtc.vn.supermarketposbackend.service.FunctionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FunctionServiceImpl implements FunctionService {

    private final FunctionRepository functionRepository;

    @Override
    public List<Function> findAll() {
        return functionRepository.findAll();
    }

    @Override
    public Function findById(Long id) {
        return functionRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_FUNCTION_ID));
    }

    @Override
    public Function findByCode(String code) {
        return functionRepository.findByCode(code)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_FUNCTION_CODE));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = Function.class)
    public Function create(FunctionRequest request) {
        if (functionRepository.existsByCode(request.code())) {
            throw new CommonException(CommonErrorCode.DUPLICATE_FUNCTION);
        }

        return functionRepository.save(Function.builder()
                .code(request.code())
                .name(request.name())
                .description(request.description())
                .build());
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = Function.class, id = "#id")
    public Function update(Long id, FunctionUpdateRequest request) {
        Function existing = findById(id);
        if (request.name() != null)
            existing.setName(request.name());
        if (request.description() != null)
            existing.setDescription(request.description());
        if (request.active() != null)
            existing.setActive(request.active());
        return functionRepository.save(existing);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = Function.class, id = "#id")
    public Function delete(Long id) {
        Function existing = findById(id);
        existing.setActive(false);
        return functionRepository.save(existing);
    }
}
