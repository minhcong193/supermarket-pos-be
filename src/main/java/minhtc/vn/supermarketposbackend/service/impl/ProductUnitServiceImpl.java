package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.ProductUnitCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductUnitUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.ProductUnitDetailResponse;
import minhtc.vn.supermarketposbackend.dto.response.SuggestedPriceResponse;
import minhtc.vn.supermarketposbackend.entity.ProductInventory;
import minhtc.vn.supermarketposbackend.entity.ProductUnit;
import minhtc.vn.supermarketposbackend.entity.Unit;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.ProductRepository;
import minhtc.vn.supermarketposbackend.repository.ProductUnitRepository;
import minhtc.vn.supermarketposbackend.repository.UnitRepository;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.ProductUnitService;
import minhtc.vn.supermarketposbackend.util.BarcodeValidator;
import minhtc.vn.supermarketposbackend.util.RoundingCalculator;
import minhtc.vn.supermarketposbackend.util.SecurityContextUtils;
import minhtc.vn.supermarketposbackend.util.StockFormatUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.math.BigDecimal;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductUnitServiceImpl implements ProductUnitService {

    private static final int MAX_CONVERSION_UNITS = 5;

    private final ProductUnitRepository productUnitRepository;
    private final ProductRepository productRepository;
    private final UnitRepository unitRepository;
    private final ProductInventoryRepository productInventoryRepository;
    private final InventoryMovementRepository inventoryMovementRepository;

    @Override
    public List<ProductUnitDetailResponse> findAll() {
        return productUnitRepository.findAll().stream()
                .map(pu -> toDetailResponse(pu, List.of()))
                .toList();
    }

    @Override
    public ProductUnitDetailResponse findById(Long id) {
        return toDetailResponse(getEntity(id), List.of());
    }

    @Override
    public List<ProductUnitDetailResponse> findAllByProductId(Long productId, boolean includeInactive) {
        List<ProductUnit> units = includeInactive
                ? productUnitRepository.findAllByProductId(productId)
                : productUnitRepository.findAllByProductIdAndActiveTrue(productId);
        return units.stream()
                .sorted(Comparator.comparing(ProductUnit::getConversionRate))
                .map(pu -> toDetailResponse(pu, List.of()))
                .toList();
    }

    /**
     * HH-03: Giá gợi ý = giá đơn vị cơ bản × tỷ lệ quy đổi.
     */
    @Override
    public SuggestedPriceResponse suggestSalePrice(Long productId, Integer conversionRate) {
        productRepository.findById(productId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID));
        if (conversionRate == null || conversionRate < 2 || conversionRate > 10000) {
            throw new CommonException(CommonErrorCode.INVALID_CONVERSION_RATE);
        }

        ProductUnit baseUnit = productUnitRepository.findByProductIdAndIsBaseUnitTrueAndActiveTrue(productId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_UNIT_ID));
        String baseUnitName = unitRepository.findById(baseUnit.getUnitId())
                .map(Unit::getName)
                .orElse("");

        long suggested = Math.multiplyExact(baseUnit.getSalePrice(), conversionRate);
        return new SuggestedPriceResponse(productId, baseUnitName, baseUnit.getSalePrice(), conversionRate, suggested);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = ProductUnit.class, resultId = "#result.id()")
    public ProductUnitDetailResponse create(ProductUnitCreateRequest request) {
        productRepository.findById(request.productId())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID));

        unitRepository.findById(request.unitId())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_UNIT_ID));

        boolean isBase = Boolean.TRUE.equals(request.isBaseUnit());
        validateConversionRate(isBase, request.conversionRate());

        if (isBase) {
            if (productUnitRepository.findByProductIdAndIsBaseUnitTrueAndActiveTrue(request.productId()).isPresent()) {
                throw new CommonException(CommonErrorCode.DUPLICATE_BASE_UNIT);
            }
        } else {
            // HH-03: Tối đa 5 đơn vị quy đổi đang hoạt động cho 1 sản phẩm
            long activeConversionCount = productUnitRepository
                    .countByProductIdAndIsBaseUnitFalseAndActiveTrue(request.productId());
            if (activeConversionCount >= MAX_CONVERSION_UNITS) {
                throw new CommonException(CommonErrorCode.PRODUCT_UNIT_MAX_CONVERSION_LIMIT);
            }
        }

        if (productUnitRepository.existsByProductIdAndUnitIdAndActiveTrue(request.productId(), request.unitId())) {
            throw new CommonException(CommonErrorCode.DUPLICATE_PRODUCT_UNIT);
        }

        if (productUnitRepository.existsByProductIdAndConversionRateAndActiveTrue(request.productId(), request.conversionRate())) {
            throw new CommonException(CommonErrorCode.DUPLICATE_CONVERSION_RATE);
        }

        List<String> warnings = new ArrayList<>();
        String barcode = normalizeBarcode(request.barcode());
        if (barcode != null) {
            if (productUnitRepository.existsByBarcode(barcode)) {
                throw new CommonException(CommonErrorCode.DUPLICATE_BARCODE);
            }
            if (!BarcodeValidator.hasValidCheckDigit(barcode)) {
                warnings.add("Mã vạch " + barcode + " sai số kiểm tra");
            }
        }

        boolean isDefaultSale = Boolean.TRUE.equals(request.isDefaultSale());
        boolean isDefaultStockIn = Boolean.TRUE.equals(request.isDefaultStockInUnit());

        if (isDefaultSale) {
            clearDefaultSale(request.productId(), null);
        }
        if (isDefaultStockIn) {
            clearDefaultStockIn(request.productId(), null);
        }

        ProductUnit saved = productUnitRepository.save(ProductUnit.builder()
                .productId(request.productId())
                .unitId(request.unitId())
                .salePrice(request.salePrice())
                .barcode(barcode)
                .conversionRate(request.conversionRate())
                .isBaseUnit(isBase)
                .isDefaultSale(isDefaultSale)
                .isDefaultStockInUnit(isDefaultStockIn)
                .active(true)
                .build());

        appendPriceBelowCostWarning(saved, warnings);
        return toDetailResponse(saved, warnings);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = ProductUnit.class, id = "#id")
    public ProductUnitDetailResponse update(Long id, ProductUnitUpdateRequest request) {
        ProductUnit existing = getEntity(id);

        if (request.version() != null && !request.version().equals(existing.getVersion())) {
            throw new CommonException(CommonErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        }

        boolean isBase = request.isBaseUnit() != null ? request.isBaseUnit() : existing.getIsBaseUnit();
        validateConversionRate(isBase, request.conversionRate());

        boolean hasTransactions = inventoryMovementRepository.existsBusinessTransactionByProductUnitId(id);

        // HH-03: Đơn vị đã có giao dịch thì không đổi được tỷ lệ quy đổi; gợi ý ngừng dùng và tạo đơn vị mới
        if (hasTransactions && (!request.conversionRate().equals(existing.getConversionRate())
                || isBase != Boolean.TRUE.equals(existing.getIsBaseUnit()))) {
            throw new CommonException(CommonErrorCode.PRODUCT_UNIT_HAS_TRANSACTIONS_RATE_LOCKED);
        }

        boolean willBeActive = request.active() != null ? request.active() : existing.getActive();
        if (Boolean.TRUE.equals(existing.getIsBaseUnit()) && !willBeActive) {
            throw new CommonException(CommonErrorCode.PRODUCT_UNIT_BASE_CANNOT_DEACTIVATE);
        }

        // Kiểm tra trùng tỷ lệ khi thay đổi tỷ lệ hoặc mở lại đơn vị
        if (willBeActive && (!request.conversionRate().equals(existing.getConversionRate()) || !existing.getActive())) {
            if (productUnitRepository.existsByProductIdAndConversionRateAndActiveTrue(
                    existing.getProductId(), request.conversionRate())) {
                throw new CommonException(CommonErrorCode.DUPLICATE_CONVERSION_RATE);
            }
        }

        List<String> warnings = new ArrayList<>();
        String barcode = normalizeBarcode(request.barcode());
        if (barcode != null && (existing.getBarcode() == null || !barcode.equalsIgnoreCase(existing.getBarcode()))) {
            if (productUnitRepository.existsByBarcode(barcode)) {
                throw new CommonException(CommonErrorCode.DUPLICATE_BARCODE);
            }
        }
        if (barcode != null && !BarcodeValidator.hasValidCheckDigit(barcode)) {
            warnings.add("Mã vạch " + barcode + " sai số kiểm tra");
        }

        if (Boolean.TRUE.equals(request.isDefaultSale()) && !Boolean.TRUE.equals(existing.getIsDefaultSale())) {
            clearDefaultSale(existing.getProductId(), id);
            existing.setIsDefaultSale(true);
        } else if (Boolean.FALSE.equals(request.isDefaultSale())) {
            existing.setIsDefaultSale(false);
        }

        if (Boolean.TRUE.equals(request.isDefaultStockInUnit())
                && !Boolean.TRUE.equals(existing.getIsDefaultStockInUnit())) {
            clearDefaultStockIn(existing.getProductId(), id);
            existing.setIsDefaultStockInUnit(true);
        } else if (Boolean.FALSE.equals(request.isDefaultStockInUnit())) {
            existing.setIsDefaultStockInUnit(false);
        }

        existing.setSalePrice(request.salePrice());
        existing.setBarcode(barcode);
        existing.setConversionRate(request.conversionRate());
        existing.setIsBaseUnit(isBase);
        if (request.active() != null) {
            existing.setActive(request.active());
        }

        ProductUnit saved = productUnitRepository.save(existing);
        appendPriceBelowCostWarning(saved, warnings);
        return toDetailResponse(saved, warnings);
    }

    /**
     * HH-03: "Ngừng dùng" đơn vị quy đổi (giữ lịch sử để tạo đơn vị mới).
     */
    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = ProductUnit.class, id = "#id")
    public ProductUnitDetailResponse deactivate(Long id) {
        ProductUnit existing = getEntity(id);
        if (Boolean.TRUE.equals(existing.getIsBaseUnit())) {
            throw new CommonException(CommonErrorCode.PRODUCT_UNIT_BASE_CANNOT_DEACTIVATE);
        }

        boolean wasDefaultSale = Boolean.TRUE.equals(existing.getIsDefaultSale());
        boolean wasDefaultStockIn = Boolean.TRUE.equals(existing.getIsDefaultStockInUnit());

        existing.setActive(false);
        existing.setIsDefaultSale(false);
        existing.setIsDefaultStockInUnit(false);
        ProductUnit saved = productUnitRepository.save(existing);

        restoreDefaultsToBaseUnitIfNeeded(existing.getProductId(), wasDefaultSale, wasDefaultStockIn);
        return toDetailResponse(saved, List.of());
    }

    /**
     * HH-03: Đơn vị đã có giao dịch không xóa hẳn được -> chỉ "Ngừng dùng".
     * Chưa có giao dịch -> xóa hẳn (trừ đơn vị cơ bản).
     */
    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = ProductUnit.class, id = "#id")
    public ProductUnitDetailResponse delete(Long id) {
        ProductUnit existing = getEntity(id);
        if (Boolean.TRUE.equals(existing.getIsBaseUnit())) {
            throw new CommonException(CommonErrorCode.PRODUCT_UNIT_BASE_CANNOT_DEACTIVATE);
        }

        boolean wasDefaultSale = Boolean.TRUE.equals(existing.getIsDefaultSale());
        boolean wasDefaultStockIn = Boolean.TRUE.equals(existing.getIsDefaultStockInUnit());
        boolean hasTransactions = inventoryMovementRepository.existsBusinessTransactionByProductUnitId(id);

        if (hasTransactions) {
            existing.setActive(false);
            existing.setIsDefaultSale(false);
            existing.setIsDefaultStockInUnit(false);
            ProductUnit saved = productUnitRepository.save(existing);
            restoreDefaultsToBaseUnitIfNeeded(existing.getProductId(), wasDefaultSale, wasDefaultStockIn);
            return toDetailResponse(saved, List.of("Đơn vị đã có giao dịch nên được chuyển sang Ngừng dùng"));
        }

        ProductUnitDetailResponse snapshot = toDetailResponse(existing, List.of());
        inventoryMovementRepository.deleteAllByProductUnitId(id);
        productUnitRepository.delete(existing);
        restoreDefaultsToBaseUnitIfNeeded(existing.getProductId(), wasDefaultSale, wasDefaultStockIn);
        return snapshot;
    }

    private ProductUnit getEntity(Long id) {
        return productUnitRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_UNIT_ID));
    }

    private void clearDefaultSale(Long productId, Long excludeId) {
        productUnitRepository.findByProductIdAndIsDefaultSaleTrueAndActiveTrue(productId).ifPresent(current -> {
            if (excludeId == null || !current.getId().equals(excludeId)) {
                current.setIsDefaultSale(false);
                productUnitRepository.save(current);
            }
        });
    }

    private void clearDefaultStockIn(Long productId, Long excludeId) {
        productUnitRepository.findByProductIdAndIsDefaultStockInUnitTrueAndActiveTrue(productId).ifPresent(current -> {
            if (excludeId == null || !current.getId().equals(excludeId)) {
                current.setIsDefaultStockInUnit(false);
                productUnitRepository.save(current);
            }
        });
    }

    private void restoreDefaultsToBaseUnitIfNeeded(Long productId, boolean restoreSale, boolean restoreStockIn) {
        if (!restoreSale && !restoreStockIn) {
            return;
        }
        productUnitRepository.findByProductIdAndIsBaseUnitTrueAndActiveTrue(productId).ifPresent(base -> {
            if (restoreSale) {
                base.setIsDefaultSale(true);
            }
            if (restoreStockIn) {
                base.setIsDefaultStockInUnit(true);
            }
            productUnitRepository.save(base);
        });
    }

    private void appendPriceBelowCostWarning(ProductUnit pu, List<String> warnings) {
        BigDecimal baseCost = getReferenceBaseCost(pu.getProductId());
        if (baseCost.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal unitCost = baseCost.multiply(BigDecimal.valueOf(pu.getConversionRate()));
            if (BigDecimal.valueOf(pu.getSalePrice()).compareTo(unitCost) < 0) {
                warnings.add("Giá bán (" + RoundingCalculator.formatVndNumber(pu.getSalePrice())
                        + " đ) thấp hơn giá vốn đơn vị (" + StockFormatUtils.formatQuantity(unitCost) + " đ)");
            }
        }
    }

    private BigDecimal getReferenceBaseCost(Long productId) {
        return productInventoryRepository.findAllByProductId(productId).stream()
                .map(ProductInventory::getAverageCost)
                .filter(Objects::nonNull)
                .filter(c -> c.compareTo(BigDecimal.ZERO) > 0)
                .findFirst()
                .orElse(BigDecimal.ZERO);
    }

    private ProductUnitDetailResponse toDetailResponse(ProductUnit pu, List<String> warnings) {
        Unit unit = unitRepository.findById(pu.getUnitId()).orElse(null);
        Long baseSalePrice = productUnitRepository.findByProductIdAndIsBaseUnitTrueAndActiveTrue(pu.getProductId())
                .map(ProductUnit::getSalePrice)
                .orElse(pu.getSalePrice());
        Long suggestedPrice = baseSalePrice * pu.getConversionRate();

        boolean canViewCost = SecurityContextUtils.hasAuthority("product_cost.view");
        BigDecimal baseCost = canViewCost ? getReferenceBaseCost(pu.getProductId()) : null;
        BigDecimal unitCost = baseCost != null ? baseCost.multiply(BigDecimal.valueOf(pu.getConversionRate())) : null;
        boolean hasTx = inventoryMovementRepository.existsBusinessTransactionByProductUnitId(pu.getId());

        return new ProductUnitDetailResponse(
                pu.getId(),
                pu.getProductId(),
                pu.getUnitId(),
                unit != null ? unit.getCode() : null,
                unit != null ? unit.getName() : "",
                pu.getSalePrice(),
                suggestedPrice,
                unitCost,
                pu.getBarcode(),
                pu.getConversionRate(),
                pu.getIsBaseUnit(),
                pu.getIsDefaultSale(),
                pu.getIsDefaultStockInUnit(),
                pu.getActive(),
                hasTx,
                pu.getVersion(),
                warnings
        );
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
