package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.ProductCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductQuickCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.S3FileInfo;
import minhtc.vn.supermarketposbackend.entity.Product;
import minhtc.vn.supermarketposbackend.dto.response.*;
import minhtc.vn.supermarketposbackend.entity.*;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.enums.MovementReferenceType;
import minhtc.vn.supermarketposbackend.enums.MovementType;
import minhtc.vn.supermarketposbackend.enums.StockStatusFilter;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.ProductGroupRepository;
import minhtc.vn.supermarketposbackend.repository.ProductRepository;
import minhtc.vn.supermarketposbackend.service.AwsS3Service;
import minhtc.vn.supermarketposbackend.service.ProductService;
import minhtc.vn.supermarketposbackend.service.ProductSkuGenerator;
import minhtc.vn.supermarketposbackend.util.StringUtils;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.*;
import minhtc.vn.supermarketposbackend.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductServiceImpl implements ProductService {

    private static final int MAX_CONVERSION_UNITS = 5;

    private final ProductRepository productRepository;
    private final ProductGroupRepository productGroupRepository;
    private final ProductUnitRepository productUnitRepository;
    private final UnitRepository unitRepository;
    private final ProductInventoryRepository productInventoryRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final BranchRepository branchRepository;
    private final BranchService branchService;
    private final StoreConfigService storeConfigService;
    private final ProductSkuGenerator productSkuGenerator;
    private final AwsS3Service awsS3Service;

    @Value("${app.r2.cdn-base-url:}")
    private String cdnBaseUrl;

    @Override
    public List<ProductDetailResponse> findAll(Long branchId, boolean includeInactive) {
        Branch branch = resolveOptionalBranch(branchId);
        List<Product> products = includeInactive
                ? productRepository.findAll()
                : productRepository.findAllByActiveTrue();
        return products.stream()
                .map(p -> toDetailResponse(p, branch, false, null, List.of()))
                .toList();
    }

    @Override
    public ProductDetailResponse findById(Long id, Long branchId) {
        Product product = getProductEntity(id);
        Branch branch = resolveOptionalBranch(branchId);
        return toDetailResponse(product, branch, false, null, List.of());
    }

    @Override
    public Page<ProductDetailResponse> search(
            String keyword,
            Long groupId,
            Long branchId,
            StockStatusFilter stockStatus,
            boolean includeInactive,
            Pageable pageable
    ) {
        Branch branch = resolveOptionalBranch(branchId);
        List<Product> candidates = includeInactive
                ? productRepository.findAll()
                : productRepository.findAllByActiveTrue();

        // Lọc theo nhóm hàng (bao gồm cả nhóm con cấp 2)
        Set<Long> allowedGroupIds = null;
        if (groupId != null) {
            Set<Long> groupIds = new HashSet<>();
            groupIds.add(groupId);
            productGroupRepository.findAllByParentId(groupId)
                    .forEach(child -> groupIds.add(child.getId()));
            allowedGroupIds = groupIds;
        }

        // Lọc theo từ khóa: tên không dấu ("hao hao" -> "Hảo Hảo"), SKU, mã vạch
        Set<Long> barcodeMatchedProductIds = null;
        String normalizedKeyword = null;
        String trimmedKeyword = null;
        if (keyword != null && !keyword.isBlank()) {
            trimmedKeyword = keyword.trim().toLowerCase(Locale.ROOT);
            normalizedKeyword = StringUtils.normalizeProductName(keyword);
            barcodeMatchedProductIds = productUnitRepository.findAllByBarcodeContainingIgnoreCase(keyword.trim())
                    .stream()
                    .map(ProductUnit::getProductId)
                    .collect(Collectors.toSet());
        }

        // Tải tồn kho của chi nhánh để lọc mức tồn
        Map<Long, ProductInventory> invByProduct = new HashMap<>();
        if (branch != null) {
            productInventoryRepository.findAllByBranchId(branch.getId())
                    .forEach(inv -> invByProduct.put(inv.getProductId(), inv));
        }

        final Set<Long> finalGroupIds = allowedGroupIds;
        final Set<Long> finalBarcodeProductIds = barcodeMatchedProductIds;
        final String finalNormalizedKw = normalizedKeyword;
        final String finalTrimmedKw = trimmedKeyword;

        List<Product> filtered = candidates.stream()
                .filter(p -> {
                    if (finalGroupIds != null && (p.getGroupId() == null || !finalGroupIds.contains(p.getGroupId()))) {
                        return false;
                    }
                    if (finalTrimmedKw != null) {
                        boolean matchName = p.getNormalizedName() != null
                                && p.getNormalizedName().contains(finalNormalizedKw);
                        boolean matchSku = p.getSku() != null
                                && p.getSku().toLowerCase(Locale.ROOT).contains(finalTrimmedKw);
                        boolean matchBarcode = finalBarcodeProductIds != null
                                && finalBarcodeProductIds.contains(p.getId());
                        if (!matchName && !matchSku && !matchBarcode) {
                            return false;
                        }
                    }
                    if (stockStatus != null) {
                        ProductInventory inv = invByProduct.get(p.getId());
                        BigDecimal qty = inv != null ? inv.getQuantityOnHand() : BigDecimal.ZERO;
                        BigDecimal threshold = inv != null ? inv.getLowStockThreshold() : null;
                        return matchesStockStatus(qty, threshold, stockStatus);
                    }
                    return true;
                })
                .toList();

        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), filtered.size());
        List<ProductDetailResponse> pageContent = start >= filtered.size()
                ? List.of()
                : filtered.subList(start, end).stream()
                .map(p -> toDetailResponse(p, branch, false, null, List.of()))
                .toList();

        return new PageImpl<>(pageContent, pageable, filtered.size());
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = Product.class, resultId = "#result.id()")
    public ProductDetailResponse create(ProductCreateRequest request) {
        boolean skuAutoGenerated = request.sku() == null || request.sku().isBlank();
        String sku = skuAutoGenerated ? productSkuGenerator.generate() : request.sku().trim();

        if (productRepository.existsBySkuIgnoreCase(sku)) {
            throw new CommonException(CommonErrorCode.DUPLICATE_PRODUCT_SKU);
        }

        String normalizedName = StringUtils.normalizeProductName(request.name());
        if (productRepository.existsByNormalizedNameAndActiveTrue(normalizedName)) {
            throw new CommonException(CommonErrorCode.DUPLICATE_PRODUCT_NAME);
        }

        if (request.groupId() != null) {
            productGroupRepository.findById(request.groupId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_GROUP_ID));
        }

        Product product = productRepository.save(Product.builder()
                .name(request.name().trim())
                .normalizedName(normalizedName)
                .sku(sku)
                .description(request.description())
                .allowFractionalSale(Boolean.TRUE.equals(request.allowFractionalSale()))
                .trackInventory(request.trackInventory() == null || request.trackInventory())
                .groupId(request.groupId())
                .active(true)
                .build());

        List<String> warnings = new ArrayList<>();
        BigDecimal initialCost = request.costPrice() != null ? request.costPrice() : BigDecimal.ZERO;
        ProductUnit baseUnit = null;

        // Tạo đơn vị cơ bản & các đơn vị quy đổi (nếu được truyền trong form tạo sản phẩm)
        if (request.unitId() != null && request.salePrice() != null) {
            unitRepository.findById(request.unitId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_UNIT_ID));

            String baseBarcode = normalizeBarcode(request.barcode());
            if (baseBarcode != null) {
                if (productUnitRepository.existsByBarcode(baseBarcode)) {
                    throw new CommonException(CommonErrorCode.DUPLICATE_BARCODE);
                }
                if (!BarcodeValidator.hasValidCheckDigit(baseBarcode)) {
                    warnings.add("Mã vạch " + baseBarcode + " sai số kiểm tra");
                }
            }

            if (initialCost.compareTo(BigDecimal.ZERO) > 0
                    && BigDecimal.valueOf(request.salePrice()).compareTo(initialCost) < 0) {
                warnings.add("Giá bán (" + RoundingCalculator.formatVndNumber(request.salePrice())
                        + " đ) thấp hơn giá vốn (" + StockFormatUtils.formatQuantity(initialCost) + " đ)");
            }

            List<ProductCreateRequest.ConversionUnitInput> convInputs =
                    request.conversionUnits() != null ? request.conversionUnits() : List.of();
            if (convInputs.size() > MAX_CONVERSION_UNITS) {
                throw new CommonException(CommonErrorCode.PRODUCT_UNIT_MAX_CONVERSION_LIMIT);
            }

            boolean convHasDefaultSale = convInputs.stream().anyMatch(c -> Boolean.TRUE.equals(c.isDefaultSale()));
            boolean convHasDefaultStockIn = convInputs.stream().anyMatch(c -> Boolean.TRUE.equals(c.isDefaultStockInUnit()));

            baseUnit = productUnitRepository.save(ProductUnit.builder()
                    .productId(product.getId())
                    .unitId(request.unitId())
                    .salePrice(request.salePrice())
                    .barcode(baseBarcode)
                    .conversionRate(1)
                    .isBaseUnit(true)
                    .isDefaultSale(!convHasDefaultSale)
                    .isDefaultStockInUnit(!convHasDefaultStockIn)
                    .active(true)
                    .build());

            Set<Long> usedUnitIds = new HashSet<>();
            usedUnitIds.add(request.unitId());
            Set<Integer> usedRates = new HashSet<>();
            usedRates.add(1);
            Set<String> usedBarcodes = new HashSet<>();
            if (baseBarcode != null) {
                usedBarcodes.add(baseBarcode);
            }

            boolean assignedDefaultSale = !convHasDefaultSale;
            boolean assignedDefaultStockIn = !convHasDefaultStockIn;

            for (ProductCreateRequest.ConversionUnitInput conv : convInputs) {
                unitRepository.findById(conv.unitId())
                        .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_UNIT_ID));
                if (!usedUnitIds.add(conv.unitId())) {
                    throw new CommonException(CommonErrorCode.DUPLICATE_PRODUCT_UNIT);
                }
                if (conv.conversionRate() == null || conv.conversionRate() < 2 || conv.conversionRate() > 10000) {
                    throw new CommonException(CommonErrorCode.INVALID_CONVERSION_RATE);
                }
                if (!usedRates.add(conv.conversionRate())) {
                    throw new CommonException(CommonErrorCode.DUPLICATE_CONVERSION_RATE);
                }

                String convBarcode = normalizeBarcode(conv.barcode());
                if (convBarcode != null) {
                    if (!usedBarcodes.add(convBarcode) || productUnitRepository.existsByBarcode(convBarcode)) {
                        throw new CommonException(CommonErrorCode.DUPLICATE_BARCODE);
                    }
                    if (!BarcodeValidator.hasValidCheckDigit(convBarcode)) {
                        warnings.add("Mã vạch " + convBarcode + " sai số kiểm tra");
                    }
                }

                // HH-03: Giá gợi ý = giá đơn vị cơ bản × tỷ lệ nếu không truyền giá riêng
                long convPrice = conv.salePrice() != null
                        ? conv.salePrice()
                        : Math.multiplyExact(request.salePrice(), conv.conversionRate());

                BigDecimal convUnitCost = initialCost.multiply(BigDecimal.valueOf(conv.conversionRate()));
                if (convUnitCost.compareTo(BigDecimal.ZERO) > 0
                        && BigDecimal.valueOf(convPrice).compareTo(convUnitCost) < 0) {
                    warnings.add("Giá bán đơn vị quy đổi (" + RoundingCalculator.formatVndNumber(convPrice)
                            + " đ) thấp hơn giá vốn quy đổi (" + StockFormatUtils.formatQuantity(convUnitCost) + " đ)");
                }

                boolean isDefSale = Boolean.TRUE.equals(conv.isDefaultSale()) && !assignedDefaultSale;
                if (isDefSale) {
                    assignedDefaultSale = true;
                }
                boolean isDefStockIn = Boolean.TRUE.equals(conv.isDefaultStockInUnit()) && !assignedDefaultStockIn;
                if (isDefStockIn) {
                    assignedDefaultStockIn = true;
                }

                productUnitRepository.save(ProductUnit.builder()
                        .productId(product.getId())
                        .unitId(conv.unitId())
                        .salePrice(convPrice)
                        .barcode(convBarcode)
                        .conversionRate(conv.conversionRate())
                        .isBaseUnit(false)
                        .isDefaultSale(isDefSale)
                        .isDefaultStockInUnit(isDefStockIn)
                        .active(true)
                        .build());
            }
        }

        // HH-01: Tồn đầu kỳ ghi vào kho chi nhánh đang làm việc; các chi nhánh khác tồn 0
        Branch workingBranch = resolveOptionalBranch(request.branchId());
        if (workingBranch != null) {
            BigDecimal initialStock = request.initialStock() != null ? request.initialStock() : BigDecimal.ZERO;
            productInventoryRepository.save(ProductInventory.builder()
                    .productId(product.getId())
                    .branchId(workingBranch.getId())
                    .quantityOnHand(initialStock)
                    .lowStockThreshold(request.lowStockThreshold())
                    .averageCost(initialCost)
                    .build());

            if (initialStock.compareTo(BigDecimal.ZERO) != 0) {
                inventoryMovementRepository.save(InventoryMovement.builder()
                        .productId(product.getId())
                        .productUnitId(baseUnit != null ? baseUnit.getId() : null)
                        .branchId(workingBranch.getId())
                        .movementType(MovementType.OPENING_STOCK)
                        .referenceType(MovementReferenceType.OPENING_BALANCE)
                        .referenceId("OPEN-" + product.getSku())
                        .unitQuantity(initialStock)
                        .conversionRate(1)
                        .baseQuantity(initialStock)
                        .unitCost(initialCost)
                        .baseUnitCost(initialCost)
                        .balanceAfter(initialStock)
                        .note("Tồn đầu kỳ khi tạo sản phẩm")
                        .build());
            }

            // Các chi nhánh hoạt động khác có tồn đầu kỳ = 0 (CN01 tồn 48, CN02 tồn 0)
            for (Branch otherBranch : branchRepository.findAllByActiveTrueOrderByIdAsc()) {
                if (!otherBranch.getId().equals(workingBranch.getId())
                        && !productInventoryRepository.existsByProductIdAndBranchId(product.getId(), otherBranch.getId())) {
                    productInventoryRepository.save(ProductInventory.builder()
                            .productId(product.getId())
                            .branchId(otherBranch.getId())
                            .quantityOnHand(BigDecimal.ZERO)
                            .lowStockThreshold(request.lowStockThreshold())
                            .averageCost(initialCost)
                            .build());
                }
            }
        }

        String notice = skuAutoGenerated
                ? "Đã tạo sản phẩm thành công với mã SKU tự sinh: " + product.getSku()
                : null;

        return toDetailResponse(product, workingBranch, skuAutoGenerated, notice, warnings);
    }

    @Override
    @Transactional
    public ProductDetailResponse quickCreate(ProductQuickCreateRequest request) {
        return create(new ProductCreateRequest(
                request.name(),
                request.sku(),
                null,
                request.allowFractionalSale(),
                request.trackInventory(),
                request.groupId(),
                request.unitId(),
                request.salePrice(),
                request.barcode(),
                request.costPrice(),
                request.initialStock(),
                null,
                request.branchId(),
                List.of()
        ));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = Product.class, id = "#id")
    public ProductDetailResponse update(Long id, ProductUpdateRequest request) {
        Product existing = getProductEntity(id);

        if (request.version() != null && !request.version().equals(existing.getVersion())) {
            throw new CommonException(CommonErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        }

        String normalizedName = StringUtils.normalizeProductName(request.name());
        boolean willBeActive = request.active() != null ? request.active() : existing.getActive();

        if (willBeActive && (!normalizedName.equalsIgnoreCase(existing.getNormalizedName()) || !existing.getActive())) {
            if (productRepository.existsByNormalizedNameAndActiveTrue(normalizedName)) {
                throw new CommonException(CommonErrorCode.DUPLICATE_PRODUCT_NAME);
            }
        }

        if (request.groupId() != null) {
            productGroupRepository.findById(request.groupId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_GROUP_ID));
        }

        existing.setName(request.name().trim());
        existing.setNormalizedName(normalizedName);
        existing.setDescription(request.description());
        if (request.allowFractionalSale() != null) {
            existing.setAllowFractionalSale(request.allowFractionalSale());
        }
        if (request.trackInventory() != null) {
            existing.setTrackInventory(request.trackInventory());
        }
        existing.setGroupId(request.groupId());
        if (request.active() != null) {
            existing.setActive(request.active());
        }

        Product saved = productRepository.save(existing);
        List<String> warnings = new ArrayList<>();

        Branch branch = resolveOptionalBranch(request.branchId());
        ProductInventory inventory = branch != null
                ? productInventoryRepository.findByProductIdAndBranchId(id, branch.getId()).orElse(null)
                : null;

        // Cập nhật giá bán / mã vạch trên đơn vị cơ bản nếu có truyền (tồn kho chỉ đọc!)
        if (request.salePrice() != null || request.barcode() != null) {
            productUnitRepository.findByProductIdAndIsBaseUnitTrueAndActiveTrue(id).ifPresent(baseUnit -> {
                if (request.salePrice() != null) {
                    baseUnit.setSalePrice(request.salePrice());
                    if (inventory != null && inventory.getAverageCost().compareTo(BigDecimal.ZERO) > 0
                            && BigDecimal.valueOf(request.salePrice()).compareTo(inventory.getAverageCost()) < 0) {
                        warnings.add("Giá bán (" + RoundingCalculator.formatVndNumber(request.salePrice())
                                + " đ) thấp hơn giá vốn (" + StockFormatUtils.formatQuantity(inventory.getAverageCost()) + " đ)");
                    }
                }
                if (request.barcode() != null) {
                    String newBarcode = normalizeBarcode(request.barcode());
                    if (newBarcode != null && (baseUnit.getBarcode() == null
                            || !newBarcode.equalsIgnoreCase(baseUnit.getBarcode()))) {
                        if (productUnitRepository.existsByBarcode(newBarcode)) {
                            throw new CommonException(CommonErrorCode.DUPLICATE_BARCODE);
                        }
                    }
                    if (newBarcode != null && !BarcodeValidator.hasValidCheckDigit(newBarcode)) {
                        warnings.add("Mã vạch " + newBarcode + " sai số kiểm tra");
                    }
                    baseUnit.setBarcode(newBarcode);
                }
                productUnitRepository.save(baseUnit);
            });
        }

        // Định mức tồn có thể cập nhật; số lượng tồn và giá vốn không sửa ở đây (HH-01)
        if (request.lowStockThreshold() != null && inventory != null) {
            inventory.setLowStockThreshold(request.lowStockThreshold());
            productInventoryRepository.save(inventory);
        }

        return toDetailResponse(saved, branch, false, null, warnings);
    }

    /**
     * HH-01: Chưa có giao dịch -> xóa hẳn. Đã có giao dịch -> chỉ chuyển "Ngừng kinh doanh".
     */
    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = Product.class, id = "#id")
    public ProductDeleteResponse delete(Long id) {
        Product existing = getProductEntity(id);
        boolean hasTransactions = inventoryMovementRepository.existsBusinessTransactionByProductId(id);

        if (hasTransactions) {
            existing.setActive(false);
            productRepository.save(existing);
            return new ProductDeleteResponse(
                    existing.getId(),
                    existing.getSku(),
                    existing.getName(),
                    false,
                    true,
                    "Sản phẩm đã có giao dịch nên được chuyển sang Ngừng kinh doanh"
            );
        }

        inventoryMovementRepository.deleteAllByProductId(id);
        productInventoryRepository.deleteByProductId(id);
        productUnitRepository.deleteAllByProductId(id);
        productRepository.delete(existing);

        return new ProductDeleteResponse(
                existing.getId(),
                existing.getSku(),
                existing.getName(),
                true,
                false,
                "Đã xóa hẳn sản phẩm"
        );
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = Product.class, id = "#id")
    public ProductDetailResponse discontinue(Long id) {
        Product existing = getProductEntity(id);
        existing.setActive(false);
        Product saved = productRepository.save(existing);
        return toDetailResponse(saved, resolveOptionalBranch(null), false, "Đã chuyển sản phẩm sang Ngừng kinh doanh", List.of());
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = Product.class, id = "#id")
    public ProductDetailResponse reactivate(Long id) {
        Product existing = getProductEntity(id);
        if (!Boolean.TRUE.equals(existing.getActive())
                && productRepository.existsByNormalizedNameAndActiveTrue(existing.getNormalizedName())) {
            throw new CommonException(CommonErrorCode.DUPLICATE_PRODUCT_NAME);
        }
        existing.setActive(true);
        Product saved = productRepository.save(existing);
        return toDetailResponse(saved, resolveOptionalBranch(null), false, "Đã mở kinh doanh lại sản phẩm", List.of());
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = Product.class, id = "#id")
    public Product uploadImage(Long id, MultipartFile image) throws IOException {
        Product product = getProductEntity(id);

        String fileKey = awsS3Service.save(image,
                buildPrefixImageStorage(product),
                StringUtils.normalizeFileName(Objects
                        .requireNonNull(image.getOriginalFilename(), "Filename không được null")));

        product.setImageStorageKey(fileKey);
        return productRepository.save(product);
    }

    /**
     * HH-01 & HH-03: Quét mã vạch (mã đơn vị cơ bản hoặc mã đơn vị quy đổi như Thùng).
     * Trả về đúng đơn vị được quét (VD: "1 Thùng × 220.000") kèm danh sách các đơn vị khác để bấm đổi.
     */
    @Override
    public BarcodeScanResponse findByBarcode(String barcode, Long branchId, boolean includeInactive) {
        String normalized = normalizeBarcode(barcode);
        if (normalized == null) {
            throw new CommonException(CommonErrorCode.BARCODE_NOT_FOUND, barcode);
        }

        ProductUnit matchedUnit = productUnitRepository.findByBarcode(normalized)
                .orElseThrow(() -> new CommonException(CommonErrorCode.BARCODE_NOT_FOUND, normalized));

        Product product = getProductEntity(matchedUnit.getProductId());

        if (!includeInactive) {
            if (!Boolean.TRUE.equals(product.getActive())) {
                throw new CommonException(CommonErrorCode.PRODUCT_INACTIVE);
            }
            if (!Boolean.TRUE.equals(matchedUnit.getActive())) {
                throw new CommonException(CommonErrorCode.PRODUCT_UNIT_INACTIVE);
            }
        }

        Branch branch = resolveOptionalBranch(branchId);
        ProductInventory inv = branch != null
                ? productInventoryRepository.findByProductIdAndBranchId(product.getId(), branch.getId()).orElse(null)
                : null;
        BigDecimal qtyOnHand = inv != null ? inv.getQuantityOnHand() : BigDecimal.ZERO;
        BigDecimal baseCost = inv != null ? inv.getAverageCost() : BigDecimal.ZERO;

        List<ProductUnit> activeUnits = productUnitRepository.findAllByProductIdAndActiveTrue(product.getId());
        Map<Long, Unit> unitMap = loadUnitMap(activeUnits, matchedUnit);
        Long baseSalePrice = activeUnits.stream()
                .filter(u -> Boolean.TRUE.equals(u.getIsBaseUnit()))
                .map(ProductUnit::getSalePrice)
                .findFirst()
                .orElse(matchedUnit.getSalePrice());

        boolean canViewCost = SecurityContextUtils.hasAuthority("product_cost.view");

        ProductUnitDetailResponse matchedDto = toUnitDetail(matchedUnit, unitMap.get(matchedUnit.getUnitId()), baseSalePrice, baseCost, canViewCost);
        List<ProductUnitDetailResponse> availableDtos = activeUnits.stream()
                .sorted(Comparator.comparing(ProductUnit::getConversionRate))
                .map(u -> toUnitDetail(u, unitMap.get(u.getUnitId()), baseSalePrice, baseCost, canViewCost))
                .toList();

        List<StockFormatUtils.UnitDescriptor> descriptors = activeUnits.stream()
                .map(u -> new StockFormatUtils.UnitDescriptor(
                        unitMap.containsKey(u.getUnitId()) ? unitMap.get(u.getUnitId()).getName() : "",
                        u.getConversionRate(),
                        Boolean.TRUE.equals(u.getIsBaseUnit())
                ))
                .toList();

        String formattedStock = StockFormatUtils.formatStockBreakdown(qtyOnHand, descriptors);
        String defaultLineDisplay = StockFormatUtils.formatInvoiceLine(
                BigDecimal.ONE,
                matchedDto.unitName(),
                matchedDto.salePrice()
        );

        boolean allowNegativeStock = Boolean.TRUE.equals(storeConfigService.getOrCreateEntity().getAllowNegativeStock());

        return new BarcodeScanResponse(
                product.getId(),
                product.getName(),
                product.getSku(),
                buildImageUrl(product.getImageStorageKey()),
                product.getAllowFractionalSale(),
                product.getTrackInventory(),
                product.getActive(),
                matchedDto,
                availableDtos,
                branch != null ? branch.getId() : null,
                qtyOnHand,
                formattedStock,
                defaultLineDisplay,
                allowNegativeStock
        );
    }

    private Product getProductEntity(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID));
    }

    private Branch resolveOptionalBranch(Long branchId) {
        if (branchId != null) {
            return branchRepository.findById(branchId)
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_BRANCH_ID));
        }
        return branchRepository.findFirstByIsDefaultTrueOrderByIdAsc()
                .or(() -> branchRepository.findFirstByActiveTrueOrderByIdAsc())
                .orElse(null);
    }

    private boolean matchesStockStatus(BigDecimal qty, BigDecimal lowThreshold, StockStatusFilter status) {
        return switch (status) {
            case IN_STOCK -> qty.compareTo(BigDecimal.ZERO) > 0;
            case LOW_STOCK -> qty.compareTo(BigDecimal.ZERO) > 0
                    && lowThreshold != null
                    && qty.compareTo(lowThreshold) <= 0;
            case OUT_OF_STOCK -> qty.compareTo(BigDecimal.ZERO) == 0;
            case NEGATIVE_STOCK -> qty.compareTo(BigDecimal.ZERO) < 0;
        };
    }

    private ProductDetailResponse toDetailResponse(
            Product product,
            Branch branch,
            boolean skuAutoGenerated,
            String notice,
            List<String> warnings
    ) {
        String groupName = product.getGroupId() != null
                ? productGroupRepository.findById(product.getGroupId()).map(ProductGroup::getName).orElse(null)
                : null;

        List<ProductUnit> productUnits = productUnitRepository.findAllByProductId(product.getId());
        Map<Long, Unit> unitMap = loadUnitMap(productUnits, null);

        Long baseSalePrice = productUnits.stream()
                .filter(u -> Boolean.TRUE.equals(u.getIsBaseUnit()) && Boolean.TRUE.equals(u.getActive()))
                .map(ProductUnit::getSalePrice)
                .findFirst()
                .orElse(null);

        ProductInventory inv = branch != null
                ? productInventoryRepository.findByProductIdAndBranchId(product.getId(), branch.getId()).orElse(null)
                : null;
        BigDecimal qtyOnHand = inv != null ? inv.getQuantityOnHand() : BigDecimal.ZERO;
        BigDecimal baseCost = inv != null ? inv.getAverageCost() : BigDecimal.ZERO;

        boolean canViewCost = SecurityContextUtils.hasAuthority("product_cost.view");

        List<ProductUnitDetailResponse> unitResponses = productUnits.stream()
                .sorted(Comparator.comparing(ProductUnit::getConversionRate))
                .map(u -> toUnitDetail(u, unitMap.get(u.getUnitId()), baseSalePrice, baseCost, canViewCost))
                .toList();

        List<StockFormatUtils.UnitDescriptor> activeDescriptors = productUnits.stream()
                .filter(u -> Boolean.TRUE.equals(u.getActive()))
                .map(u -> new StockFormatUtils.UnitDescriptor(
                        unitMap.containsKey(u.getUnitId()) ? unitMap.get(u.getUnitId()).getName() : "",
                        u.getConversionRate(),
                        Boolean.TRUE.equals(u.getIsBaseUnit())
                ))
                .toList();
        String formattedStock = StockFormatUtils.formatStockBreakdown(qtyOnHand, activeDescriptors);

        ProductInventoryResponse invResponse = branch == null ? null : new ProductInventoryResponse(
                inv != null ? inv.getId() : null,
                product.getId(),
                branch.getId(),
                branch.getCode(),
                branch.getName(),
                qtyOnHand,
                formattedStock,
                inv != null ? inv.getLowStockThreshold() : null,
                canViewCost ? baseCost : null,
                inv != null ? inv.getVersion() : 0L,
                inv != null ? inv.getUpdatedAt() : null
        );

        boolean hasTransactions = inventoryMovementRepository.existsBusinessTransactionByProductId(product.getId());

        return new ProductDetailResponse(
                product.getId(),
                product.getName(),
                product.getNormalizedName(),
                product.getSku(),
                product.getDescription(),
                product.getImageStorageKey(),
                buildImageUrl(product.getImageStorageKey()),
                product.getAllowFractionalSale(),
                product.getTrackInventory(),
                product.getGroupId(),
                groupName,
                product.getActive(),
                product.getVersion(),
                hasTransactions,
                unitResponses,
                invResponse,
                skuAutoGenerated,
                notice,
                warnings,
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }

    private ProductUnitDetailResponse toUnitDetail(
            ProductUnit pu,
            Unit unit,
            Long baseSalePrice,
            BigDecimal baseCost,
            boolean canViewCost
    ) {
        Long suggestedPrice = baseSalePrice != null
                ? baseSalePrice * pu.getConversionRate()
                : pu.getSalePrice();
        BigDecimal unitCost = canViewCost && baseCost != null
                ? baseCost.multiply(BigDecimal.valueOf(pu.getConversionRate()))
                : null;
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
                List.of()
        );
    }

    private Map<Long, Unit> loadUnitMap(List<ProductUnit> productUnits, ProductUnit extra) {
        Set<Long> unitIds = productUnits.stream()
                .map(ProductUnit::getUnitId)
                .collect(Collectors.toSet());
        if (extra != null) {
            unitIds.add(extra.getUnitId());
        }
        if (unitIds.isEmpty()) {
            return Map.of();
        }
        return unitRepository.findAllById(unitIds).stream()
                .collect(Collectors.toMap(Unit::getId, Function.identity()));
    }

    private String normalizeBarcode(String barcode) {
        if (barcode == null || barcode.isBlank()) {
            return null;
        }
        return barcode.trim();
    }

    private String buildPrefixImageStorage(Product product) {
        return "product/%d".formatted(product.getId());
    }

    private String buildImageUrl(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return null;
        }
        if (cdnBaseUrl == null || cdnBaseUrl.isBlank()) {
            return storageKey;
        }
        return cdnBaseUrl.endsWith("/") ? cdnBaseUrl + storageKey : cdnBaseUrl + "/" + storageKey;
    }
}
