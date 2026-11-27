package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.ProductInventoryCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductInventoryUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.ProductInventory;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.ProductInventoryRepository;
import minhtc.vn.supermarketposbackend.repository.ProductRepository;
import minhtc.vn.supermarketposbackend.service.ProductInventoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductInventoryServiceImpl implements ProductInventoryService {

    private final ProductInventoryRepository productInventoryRepository;
    private final ProductRepository productRepository;

    @Override
    public List<ProductInventory> findAll() {
        return productInventoryRepository.findAll();
    }

    @Override
    public ProductInventory findById(Long id) {
        return productInventoryRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_INVENTORY_ID));
    }

    @Override
    public ProductInventory findByProductId(Long productId) {
        return productInventoryRepository.findByProductId(productId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_INVENTORY_ID));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = ProductInventory.class)
    public ProductInventory create(ProductInventoryCreateRequest request) {
        productRepository.findById(request.productId())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID));

        if (productInventoryRepository.existsByProductId(request.productId())) {
            throw new CommonException(CommonErrorCode.DUPLICATE_PRODUCT_INVENTORY);
        }

        return productInventoryRepository.save(ProductInventory.builder()
                .productId(request.productId())
                .quantityOnHand(request.quantityOnHand())
                .lowStockThreshold(request.lowStockThreshold())
                .averageCost(request.averageCost())
                .build());
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = ProductInventory.class, id = "#id")
    public ProductInventory update(Long id, ProductInventoryUpdateRequest request) {
        ProductInventory existing = findById(id);

        existing.setQuantityOnHand(request.quantityOnHand());
        existing.setLowStockThreshold(request.lowStockThreshold());
        existing.setAverageCost(request.averageCost());

        return productInventoryRepository.save(existing);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = ProductInventory.class, id = "#id")
    public ProductInventory delete(Long id) {
        ProductInventory existing = findById(id);
        productInventoryRepository.delete(existing);
        return existing;
    }
}
