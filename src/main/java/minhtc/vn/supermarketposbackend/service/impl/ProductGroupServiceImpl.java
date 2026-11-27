package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.ProductGroupCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductGroupUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.ProductGroup;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.ProductGroupRepository;
import minhtc.vn.supermarketposbackend.service.ProductGroupService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductGroupServiceImpl implements ProductGroupService {

    private final ProductGroupRepository productGroupRepository;

    @Override
    public List<ProductGroup> findAll() {
        return productGroupRepository.findAll();
    }

    @Override
    public ProductGroup findById(Long id) {
        return productGroupRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_GROUP_ID));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = ProductGroup.class)
    public ProductGroup create(ProductGroupCreateRequest request) {
        productGroupRepository.findByCodeIgnoreCase(request.code().trim())
                .ifPresent(pg -> {
                    throw new CommonException(CommonErrorCode.DUPLICATE_PRODUCT_GROUP_CODE);
                });

        if (request.parentId() != null) {
            productGroupRepository.findById(request.parentId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_GROUP_ID));
        }

        return productGroupRepository.save(ProductGroup.builder()
                .parentId(request.parentId())
                .name(request.name().trim())
                .code(request.code().trim())
                .description(request.description())
                .active(true)
                .build());
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = ProductGroup.class, id = "#id")
    public ProductGroup update(Long id, ProductGroupUpdateRequest request) {
        ProductGroup existing = findById(id);

        if (request.parentId() != null) {
            if (request.parentId().equals(id)) {
                throw new CommonException(CommonErrorCode.PRODUCT_GROUP_SELF_PARENT);
            }
            productGroupRepository.findById(request.parentId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_GROUP_ID));
        }

        existing.setParentId(request.parentId());
        existing.setName(request.name().trim());
        existing.setDescription(request.description());
        if (request.active() != null) {
            existing.setActive(request.active());
        }

        return productGroupRepository.save(existing);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = ProductGroup.class, id = "#id")
    public ProductGroup delete(Long id) {
        ProductGroup existing = findById(id);
        existing.setActive(false);
        return productGroupRepository.save(existing);
    }
}
