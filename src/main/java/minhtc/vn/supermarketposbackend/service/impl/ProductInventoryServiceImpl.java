package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.ProductCostUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductInventoryCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductInventoryUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.ProductInventoryResponse;
import minhtc.vn.supermarketposbackend.entity.Branch;
import minhtc.vn.supermarketposbackend.entity.ProductInventory;
import minhtc.vn.supermarketposbackend.entity.ProductUnit;
import minhtc.vn.supermarketposbackend.entity.Unit;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.ProductInventoryRepository;
import minhtc.vn.supermarketposbackend.repository.ProductRepository;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.BranchService;
import minhtc.vn.supermarketposbackend.service.ProductInventoryService;
import minhtc.vn.supermarketposbackend.util.SecurityContextUtils;
import minhtc.vn.supermarketposbackend.util.StockFormatUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductInventoryServiceImpl implements ProductInventoryService {

    private final ProductInventoryRepository productInventoryRepository;
    private final ProductRepository productRepository;
    private final ProductUnitRepository productUnitRepository;
    private final UnitRepository unitRepository;
    private final BranchRepository branchRepository;
    private final BranchService branchService;

    @Override
    public List<ProductInventoryResponse> findAll() {
        return productInventoryRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public ProductInventoryResponse findById(Long id) {
        ProductInventory inv = productInventoryRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_INVENTORY_ID));
        return toResponse(inv);
    }

    @Override
    public ProductInventoryResponse findByProductId(Long productId, Long branchId) {
        productRepository.findById(productId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID));
        Branch branch = resolveBranch(branchId);

        Optional<ProductInventory> invOpt = productInventoryRepository.findByProductIdAndBranchId(productId, branch.getId());
        if (invOpt.isPresent()) {
            return toResponse(invOpt.get(), branch);
        }

        // Nếu chi nhánh chưa có dòng tồn kho -> tồn là 0 (HH-01: CN01 tồn 48, CN02 tồn 0)
        return buildZeroResponse(productId, branch);
    }

    @Override
    public List<ProductInventoryResponse> findAllByProductIdAcrossBranches(Long productId) {
        productRepository.findById(productId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID));

        List<Branch> activeBranches = branchRepository.findAllByActiveTrueOrderByIdAsc();
        Map<Long, ProductInventory> invByBranch = productInventoryRepository.findAllByProductId(productId).stream()
                .collect(Collectors.toMap(ProductInventory::getBranchId, Function.identity(), (a, b) -> a));

        List<ProductInventoryResponse> result = new ArrayList<>();
        for (Branch branch : activeBranches) {
            ProductInventory inv = invByBranch.get(branch.getId());
            result.add(inv != null ? toResponse(inv, branch) : buildZeroResponse(productId, branch));
        }
        return result;
    }

    @Override
    public List<ProductInventoryResponse> findAllByBranchId(Long branchId, boolean hasStockOnly) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_BRANCH_ID));

        return productInventoryRepository.findAllByBranchId(branchId).stream()
                .filter(inv -> !hasStockOnly || inv.getQuantityOnHand().compareTo(BigDecimal.ZERO) != 0)
                .map(inv -> toResponse(inv, branch))
                .toList();
    }

    @Override
    @Transactional
    public ProductInventory getOrCreateEntity(Long productId, Long branchId) {
        productRepository.findById(productId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID));
        Branch branch = resolveBranch(branchId);

        return productInventoryRepository.findByProductIdAndBranchId(productId, branch.getId())
                .orElseGet(() -> productInventoryRepository.save(ProductInventory.builder()
                        .productId(productId)
                        .branchId(branch.getId())
                        .quantityOnHand(BigDecimal.ZERO)
                        .averageCost(BigDecimal.ZERO)
                        .build()));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = ProductInventory.class, resultId = "#result.id()")
    public ProductInventoryResponse create(ProductInventoryCreateRequest request) {
        productRepository.findById(request.productId())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID));
        Branch branch = resolveBranch(request.branchId());

        if (productInventoryRepository.existsByProductIdAndBranchId(request.productId(), branch.getId())) {
            throw new CommonException(CommonErrorCode.DUPLICATE_PRODUCT_INVENTORY);
        }

        ProductInventory saved = productInventoryRepository.save(ProductInventory.builder()
                .productId(request.productId())
                .branchId(branch.getId())
                .quantityOnHand(request.quantityOnHand())
                .lowStockThreshold(request.lowStockThreshold())
                .averageCost(request.averageCost())
                .build());
        return toResponse(saved, branch);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = ProductInventory.class, id = "#id")
    public ProductInventoryResponse update(Long id, ProductInventoryUpdateRequest request) {
        ProductInventory existing = productInventoryRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_INVENTORY_ID));

        existing.setQuantityOnHand(request.quantityOnHand());
        existing.setLowStockThreshold(request.lowStockThreshold());
        existing.setAverageCost(request.averageCost());

        return toResponse(productInventoryRepository.save(existing));
    }

    /**
     * HH-01: Chỉ Admin được sửa tay giá vốn, bắt buộc có lý do, ghi nhận vào nhật ký (HT-03).
     */
    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = ProductInventory.class, id = "#inventoryId", reason = "#request.reason()")
    public ProductInventoryResponse updateAverageCost(Long inventoryId, ProductCostUpdateRequest request) {
        if (request.reason() == null || request.reason().isBlank()) {
            throw new CommonException(CommonErrorCode.COST_UPDATE_REASON_BLANK);
        }
        ProductInventory existing = productInventoryRepository.findById(inventoryId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_INVENTORY_ID));

        if (request.version() != null && !request.version().equals(existing.getVersion())) {
            throw new CommonException(CommonErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        }

        existing.setAverageCost(request.averageCost());
        ProductInventory saved = productInventoryRepository.save(existing);
        return toResponse(saved);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = ProductInventory.class, id = "#id")
    public ProductInventory delete(Long id) {
        ProductInventory existing = productInventoryRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_INVENTORY_ID));
        productInventoryRepository.delete(existing);
        return existing;
    }

    private Branch resolveBranch(Long branchId) {
        if (branchId == null) {
            return branchService.getDefaultOrFirstActiveBranch();
        }
        return branchRepository.findById(branchId)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_BRANCH_ID));
    }

    private ProductInventoryResponse toResponse(ProductInventory inv) {
        Branch branch = branchRepository.findById(inv.getBranchId()).orElse(null);
        return toResponse(inv, branch);
    }

    private ProductInventoryResponse toResponse(ProductInventory inv, Branch branch) {
        String formatted = formatProductStock(inv.getProductId(), inv.getQuantityOnHand());
        boolean canViewCost = SecurityContextUtils.hasAuthority("product_cost.view");
        return new ProductInventoryResponse(
                inv.getId(),
                inv.getProductId(),
                inv.getBranchId(),
                branch != null ? branch.getCode() : null,
                branch != null ? branch.getName() : null,
                inv.getQuantityOnHand(),
                formatted,
                inv.getLowStockThreshold(),
                canViewCost ? inv.getAverageCost() : null,
                inv.getVersion(),
                inv.getUpdatedAt()
        );
    }

    private ProductInventoryResponse buildZeroResponse(Long productId, Branch branch) {
        String formatted = formatProductStock(productId, BigDecimal.ZERO);
        boolean canViewCost = SecurityContextUtils.hasAuthority("product_cost.view");
        return new ProductInventoryResponse(
                null,
                productId,
                branch.getId(),
                branch.getCode(),
                branch.getName(),
                BigDecimal.ZERO,
                formatted,
                null,
                canViewCost ? BigDecimal.ZERO : null,
                0L,
                null
        );
    }

    private String formatProductStock(Long productId, BigDecimal baseQty) {
        List<ProductUnit> activeUnits = productUnitRepository.findAllByProductIdAndActiveTrue(productId);
        if (activeUnits.isEmpty()) {
            return StockFormatUtils.formatQuantity(baseQty);
        }
        Set<Long> unitIds = activeUnits.stream().map(ProductUnit::getUnitId).collect(Collectors.toSet());
        Map<Long, String> unitNames = unitRepository.findAllById(unitIds).stream()
                .collect(Collectors.toMap(Unit::getId, Unit::getName));

        List<StockFormatUtils.UnitDescriptor> descriptors = activeUnits.stream()
                .map(pu -> new StockFormatUtils.UnitDescriptor(
                        unitNames.getOrDefault(pu.getUnitId(), ""),
                        pu.getConversionRate(),
                        Boolean.TRUE.equals(pu.getIsBaseUnit())
                ))
                .toList();
        return StockFormatUtils.formatStockBreakdown(baseQty, descriptors);
    }
}
