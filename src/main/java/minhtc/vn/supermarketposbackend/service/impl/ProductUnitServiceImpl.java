package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.ProductUnitCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductUnitUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.ProductUnit;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.ProductRepository;
import minhtc.vn.supermarketposbackend.repository.ProductUnitRepository;
import minhtc.vn.supermarketposbackend.repository.UnitRepository;
import minhtc.vn.supermarketposbackend.service.ProductUnitService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductUnitServiceImpl implements ProductUnitService {

    private final ProductUnitRepository productUnitRepository;
    private final ProductRepository productRepository;
    private final UnitRepository unitRepository;

    @Override
    public List<ProductUnit> findAll() {
        return productUnitRepository.findAll();
    }

    @Override
    public ProductUnit findById(Long id) {
        return productUnitRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_UNIT_ID));
    }

    @Override
    public List<ProductUnit> findAllByProductId(Long productId) {
        return productUnitRepository.findAllByProductId(productId);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = ProductUnit.class)
    public ProductUnit create(ProductUnitCreateRequest request) {
        productRepository.findById(request.productId())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID));

        unitRepository.findById(request.unitId())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_UNIT_ID));

        boolean isBase = Boolean.TRUE.equals(request.isBaseUnit());
        validateConversionRate(isBase, request.conversionRate());

        if (productUnitRepository.existsByProductIdAndUnitIdAndActiveTrue(request.productId(), request.unitId())) {
            throw new CommonException(CommonErrorCode.DUPLICATE_PRODUCT_UNIT);
        }

        String barcode = normalizeBarcode(request.barcode());
        if (barcode != null && productUnitRepository.existsByBarcode(barcode)) {
            throw new CommonException(CommonErrorCode.DUPLICATE_BARCODE);
        }

        return productUnitRepository.save(ProductUnit.builder()
                .productId(request.productId())
                .unitId(request.unitId())
                .salePrice(request.salePrice())
                .barcode(barcode)
                .conversionRate(request.conversionRate())
                .isBaseUnit(isBase)
                .isDefaultSale(Boolean.TRUE.equals(request.isDefaultSale()))
                .isDefaultStockInUnit(Boolean.TRUE.equals(request.isDefaultStockInUnit()))
                .active(true)
                .build());
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = ProductUnit.class, id = "#id")
    public ProductUnit update(Long id, ProductUnitUpdateRequest request) {
        ProductUnit existing = findById(id);

        boolean isBase = request.isBaseUnit() != null ? request.isBaseUnit() : existing.getIsBaseUnit();
        validateConversionRate(isBase, request.conversionRate());

        String barcode = normalizeBarcode(request.barcode());
        if (barcode != null && (existing.getBarcode() == null || !barcode.equalsIgnoreCase(existing.getBarcode()))) {
            if (productUnitRepository.existsByBarcode(barcode)) {
                throw new CommonException(CommonErrorCode.DUPLICATE_BARCODE);
            }
        }

        existing.setSalePrice(request.salePrice());
        existing.setBarcode(barcode);
        existing.setConversionRate(request.conversionRate());
        existing.setIsBaseUnit(isBase);
        if (request.isDefaultSale() != null) {
            existing.setIsDefaultSale(request.isDefaultSale());
        }
        if (request.isDefaultStockInUnit() != null) {
            existing.setIsDefaultStockInUnit(request.isDefaultStockInUnit());
        }
        if (request.active() != null) {
            existing.setActive(request.active());
        }

        return productUnitRepository.save(existing);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = ProductUnit.class, id = "#id")
    public ProductUnit delete(Long id) {
        ProductUnit existing = findById(id);
        existing.setActive(false);
        return productUnitRepository.save(existing);
    }

    private void validateConversionRate(boolean isBaseUnit, Integer conversionRate) {
        if (conversionRate == null) {
            throw new CommonException(CommonErrorCode.CONVERSION_RATE_NOTNULL);
        }
        if (isBaseUnit && conversionRate != 1) {
            throw new CommonException(CommonErrorCode.INVALID_CONVERSION_RATE);
        }
        if (!isBaseUnit && (conversionRate < 2 || conversionRate > 10000)) {
            throw new CommonException(CommonErrorCode.INVALID_CONVERSION_RATE);
        }
    }

    private String normalizeBarcode(String barcode) {
        if (barcode == null || barcode.isBlank()) {
            return null;
        }
        return barcode.trim();
    }
}
