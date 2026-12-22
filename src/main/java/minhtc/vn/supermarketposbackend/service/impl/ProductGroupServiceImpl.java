package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.ProductGroupCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductGroupUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.Product;
import minhtc.vn.supermarketposbackend.entity.ProductGroup;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.ProductGroupRepository;
import minhtc.vn.supermarketposbackend.repository.ProductRepository;
import minhtc.vn.supermarketposbackend.service.ProductGroupService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductGroupServiceImpl implements ProductGroupService {

    private final ProductGroupRepository productGroupRepository;
    private final ProductRepository productRepository;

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

        // HH-01: Nhóm hàng tối đa 2 cấp (cấp 1: parentId == null, cấp 2: parent là cấp 1)
        if (request.parentId() != null) {
            ProductGroup parent = productGroupRepository.findById(request.parentId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_GROUP_ID));
            if (parent.getParentId() != null) {
                throw new CommonException(CommonErrorCode.PRODUCT_GROUP_MAX_DEPTH);
            }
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

        if (request.version() != null && !request.version().equals(existing.getVersion())) {
            throw new CommonException(CommonErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        }

        if (request.parentId() != null) {
            if (request.parentId().equals(id)) {
                throw new CommonException(CommonErrorCode.PRODUCT_GROUP_SELF_PARENT);
            }
            ProductGroup parent = productGroupRepository.findById(request.parentId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_GROUP_ID));
            // Cha phải là cấp 1
            if (parent.getParentId() != null) {
                throw new CommonException(CommonErrorCode.PRODUCT_GROUP_MAX_DEPTH);
            }
            // Nhóm đang có nhóm con không được chuyển xuống cấp 2 (sẽ tạo thành cấp 3)
            if (productGroupRepository.existsByParentId(id)) {
                throw new CommonException(CommonErrorCode.PRODUCT_GROUP_MAX_DEPTH);
            }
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
    public ProductGroup delete(Long id, Long transferToGroupId) {
        ProductGroup existing = findById(id);

        if (productGroupRepository.existsByParentIdAndActiveTrue(id)) {
            throw new CommonException(CommonErrorCode.PRODUCT_GROUP_HAS_CHILDREN);
        }

        // HH-01: Xóa nhóm phải chuyển sản phẩm sang nhóm khác trước
        List<Product> productsInGroup = productRepository.findAllByGroupId(id);
        if (!productsInGroup.isEmpty()) {
            if (transferToGroupId == null) {
                throw new CommonException(CommonErrorCode.PRODUCT_GROUP_HAS_PRODUCTS, productsInGroup.size());
            }
            if (transferToGroupId.equals(id)) {
                throw new CommonException(CommonErrorCode.PRODUCT_GROUP_TRANSFER_SAME);
            }
            productGroupRepository.findById(transferToGroupId)
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_GROUP_ID));

            for (Product product : productsInGroup) {
                product.setGroupId(transferToGroupId);
            }
            productRepository.saveAll(productsInGroup);
        }

        existing.setActive(false);
        return productGroupRepository.save(existing);
    }
}
