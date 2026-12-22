package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.StocktakeRequest;
import minhtc.vn.supermarketposbackend.dto.response.StocktakeResponse;
import minhtc.vn.supermarketposbackend.entity.Branch;
import minhtc.vn.supermarketposbackend.entity.Product;
import minhtc.vn.supermarketposbackend.entity.Stocktake;
import minhtc.vn.supermarketposbackend.entity.StocktakeItem;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.enums.DocumentType;
import minhtc.vn.supermarketposbackend.enums.StocktakeStatus;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.ProductRepository;
import minhtc.vn.supermarketposbackend.repository.StocktakeItemRepository;
import minhtc.vn.supermarketposbackend.repository.StocktakeRepository;
import minhtc.vn.supermarketposbackend.service.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StocktakeServiceImpl implements StocktakeService {

    private final StocktakeRepository stocktakeRepository;
    private final StocktakeItemRepository stocktakeItemRepository;
    private final ProductRepository productRepository;
    private final BranchAccessService branchAccessService;
    private final StockLedgerService stockLedgerService;
    private final DocumentSequenceService documentSequenceService;
    private final IdempotencyService idempotencyService;

    @Override
    @Transactional
    public StocktakeResponse create(StocktakeRequest request) {
        return idempotencyService.execute(
                request.idempotencyKey(),
                "POST:/api/v1/stocktakes",
                StocktakeResponse.class,
                () -> createInternal(request)
        );
    }

    @Audited(action = AuditAction.CREATE, entityClass = Stocktake.class, resultId = "#result.id()")
    protected StocktakeResponse createInternal(StocktakeRequest request) {
        Branch branch = branchAccessService.resolveAndVerifyBranchForRequest(request.branchId());
        String code = documentSequenceService.nextCode(branch.getId(), DocumentType.STOCKTAKE);

        Stocktake stocktake = stocktakeRepository.save(Stocktake.builder()
                .code(code)
                .branchId(branch.getId())
                .status(StocktakeStatus.COUNTING)
                .note(request.note())
                .build());

        List<StocktakeItem> items = saveItems(stocktake.getId(), request.items());
        return toResponse(stocktake, items);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = Stocktake.class, id = "#id")
    public StocktakeResponse updateCounting(Long id, StocktakeRequest request) {
        Stocktake stocktake = stocktakeRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(stocktake.getBranchId());

        if (stocktake.getStatus() != StocktakeStatus.COUNTING) {
            throw CommonException.withDetails(
                    CommonErrorCode.INVALID_STATE,
                    Map.of("state", stocktake.getStatus().name())
            );
        }
        if (request.version() != null && !request.version().equals(stocktake.getVersion())) {
            throw new CommonException(CommonErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        }

        stocktake.setNote(request.note());
        Stocktake saved = stocktakeRepository.save(stocktake);

        stocktakeItemRepository.deleteAllByStocktakeId(id);
        List<StocktakeItem> items = saveItems(id, request.items());
        return toResponse(saved, items);
    }

    /**
     * Mục 8.4, 9 & R-PQ-09 (AC-08):
     * - Không tự duyệt phiếu do chính mình lập (trừ Admin khi cửa hàng chỉ có 1 người dùng).
     * - So số đếm với TỒN THỰC TẠI LÚC DUYỆT (không phải lúc tạo phiếu), không đổi giá vốn.
     */
    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = Stocktake.class, id = "#id")
    public StocktakeResponse approve(Long id) {
        Stocktake stocktake = stocktakeRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(stocktake.getBranchId());

        if (stocktake.getStatus() != StocktakeStatus.COUNTING) {
            throw CommonException.withDetails(
                    CommonErrorCode.INVALID_STATE,
                    Map.of("state", stocktake.getStatus().name())
            );
        }

        // R-PQ-09 & AC-08: Chống tự duyệt
        branchAccessService.assertNotSelfApproval(stocktake.getCreatedBy());

        List<StocktakeItem> items = stocktakeItemRepository.findAllByStocktakeIdOrderByIdAsc(id);
        List<Long> productIds = items.stream().map(StocktakeItem::getProductId).distinct().sorted().toList();
        stockLedgerService.lockBranchInventories(stocktake.getBranchId(), productIds);

        for (StocktakeItem item : items) {
            BigDecimal systemOnHandNow = stockLedgerService.getOnHandQuantity(stocktake.getBranchId(), item.getProductId());
            BigDecimal variance = item.getCountedBaseQuantity().subtract(systemOnHandNow);
            long currentCost = stockLedgerService.getCurrentAverageCost(item.getProductId());

            item.setSystemBaseQuantity(systemOnHandNow);
            item.setVarianceBaseQuantity(variance);
            item.setUnitCostAtApproval(currentCost);
            stocktakeItemRepository.save(item);

            if (variance.compareTo(BigDecimal.ZERO) != 0) {
                stockLedgerService.recordStocktakeAdjustment(
                        stocktake.getBranchId(),
                        item.getProductId(),
                        variance,
                        stocktake.getCode(),
                        "Cân bằng kiểm kê " + stocktake.getCode()
                );
            }
        }

        stocktake.setStatus(StocktakeStatus.BALANCED);
        stocktake.setApprovedBy(branchAccessService.getCurrentUsername());
        stocktake.setApprovedAt(LocalDateTime.now());
        Stocktake saved = stocktakeRepository.save(stocktake);

        return toResponse(saved, items);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = Stocktake.class, id = "#id")
    public StocktakeResponse cancel(Long id) {
        Stocktake stocktake = stocktakeRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(stocktake.getBranchId());

        if (stocktake.getStatus() != StocktakeStatus.COUNTING) {
            throw CommonException.withDetails(
                    CommonErrorCode.INVALID_STATE,
                    Map.of("state", stocktake.getStatus().name())
            );
        }

        stocktake.setStatus(StocktakeStatus.CANCELLED);
        stocktake.setCancelledBy(branchAccessService.getCurrentUsername());
        stocktake.setCancelledAt(LocalDateTime.now());
        Stocktake saved = stocktakeRepository.save(stocktake);

        List<StocktakeItem> items = stocktakeItemRepository.findAllByStocktakeIdOrderByIdAsc(id);
        return toResponse(saved, items);
    }

    @Override
    public StocktakeResponse findById(Long id) {
        Stocktake stocktake = stocktakeRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(stocktake.getBranchId());
        return toResponse(stocktake, stocktakeItemRepository.findAllByStocktakeIdOrderByIdAsc(id));
    }

    @Override
    public List<StocktakeResponse> findAllInScope() {
        Set<Long> branchIds = branchAccessService.getAccessibleBranchIds();
        if (branchIds.isEmpty()) {
            return List.of();
        }
        return stocktakeRepository.findAllByBranchIdInOrderByCreatedAtDesc(branchIds).stream()
                .map(s -> toResponse(s, stocktakeItemRepository.findAllByStocktakeIdOrderByIdAsc(s.getId())))
                .toList();
    }

    private List<StocktakeItem> saveItems(Long stocktakeId, List<StocktakeRequest.ItemRequest> reqItems) {
        Map<Long, BigDecimal> mergedByProduct = new LinkedHashMap<>();
        for (StocktakeRequest.ItemRequest req : reqItems) {
            mergedByProduct.put(req.productId(), req.countedBaseQuantity());
        }
        List<StocktakeItem> saved = new ArrayList<>(mergedByProduct.size());
        for (Map.Entry<Long, BigDecimal> entry : mergedByProduct.entrySet()) {
            Product product = productRepository.findById(entry.getKey())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID));
            saved.add(stocktakeItemRepository.save(StocktakeItem.builder()
                    .stocktakeId(stocktakeId)
                    .productId(product.getId())
                    .productName(product.getName())
                    .countedBaseQuantity(entry.getValue())
                    .build()));
        }
        return saved;
    }

    private StocktakeResponse toResponse(Stocktake s, List<StocktakeItem> items) {
        boolean canViewCost = branchAccessService.canViewCost();
        List<StocktakeResponse.ItemResponse> itemDtos = items.stream()
                .map(i -> new StocktakeResponse.ItemResponse(
                        i.getId(),
                        i.getProductId(),
                        i.getProductName(),
                        i.getCountedBaseQuantity(),
                        i.getSystemBaseQuantity(),
                        i.getVarianceBaseQuantity(),
                        canViewCost ? i.getUnitCostAtApproval() : null
                ))
                .toList();

        return new StocktakeResponse(
                s.getId(),
                s.getCode(),
                s.getBranchId(),
                s.getStatus(),
                s.getNote(),
                s.getCreatedBy(),
                s.getApprovedBy(),
                s.getApprovedAt(),
                s.getCancelledBy(),
                s.getCancelledAt(),
                s.getVersion(),
                itemDtos
        );
    }
}
