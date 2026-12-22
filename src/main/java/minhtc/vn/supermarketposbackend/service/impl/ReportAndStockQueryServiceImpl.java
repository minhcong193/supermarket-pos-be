package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.dto.response.*;
import minhtc.vn.supermarketposbackend.entity.*;
import minhtc.vn.supermarketposbackend.enums.SaleOrderStatus;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.BranchAccessService;
import minhtc.vn.supermarketposbackend.service.ReportAndStockQueryService;
import minhtc.vn.supermarketposbackend.service.ReservedStockProvider;
import minhtc.vn.supermarketposbackend.service.WorkShiftService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportAndStockQueryServiceImpl implements ReportAndStockQueryService {

    private final ProductRepository productRepository;
    private final ProductInventoryRepository productInventoryRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final SaleOrderRepository saleOrderRepository;
    private final SaleOrderItemRepository saleOrderItemRepository;
    private final SaleOrderPaymentRepository saleOrderPaymentRepository;
    private final ReturnOrderRepository returnOrderRepository;
    private final ReservedStockProvider reservedStockProvider;
    private final BranchAccessService branchAccessService;
    private final WorkShiftService workShiftService;

    @Override
    public List<StockAvailabilityResponse> getStockAvailability(Long branchId) {
        Branch branch = branchAccessService.resolveAndVerifyBranchForRequest(branchId);
        boolean canViewCost = branchAccessService.canViewCost();

        List<ProductInventory> invs = productInventoryRepository.findAllByBranchId(branch.getId());
        Map<Long, BigDecimal> reservedMap = reservedStockProvider.getReservedQuantitiesByBranch(branch.getId());
        Map<Long, Product> productMap = loadProductMap(invs.stream().map(ProductInventory::getProductId).toList());

        List<StockAvailabilityResponse> result = new ArrayList<>(invs.size());
        for (ProductInventory inv : invs) {
            Product p = productMap.get(inv.getProductId());
            BigDecimal onHand = inv.getQuantityOnHand();
            BigDecimal reserved = reservedMap.getOrDefault(inv.getProductId(), BigDecimal.ZERO);
            BigDecimal available = onHand.subtract(reserved);
            Long avgCost = canViewCost ? inv.getAverageCost().setScale(0, RoundingMode.HALF_UP).longValue() : null;
            Long stockValue = canViewCost
                    ? onHand.multiply(BigDecimal.valueOf(avgCost)).setScale(0, RoundingMode.HALF_UP).longValue()
                    : null;

            result.add(new StockAvailabilityResponse(
                    inv.getProductId(),
                    p != null ? p.getSku() : null,
                    p != null ? p.getName() : null,
                    branch.getId(),
                    onHand,
                    reserved,
                    available,
                    inv.getLowStockThreshold(),
                    avgCost,
                    stockValue
            ));
        }
        return result;
    }

    @Override
    public List<StockCardEntryResponse> getStockLedger(Long productId, Long branchId) {
        Branch branch = branchAccessService.resolveAndVerifyBranchForRequest(branchId);
        boolean canViewCost = branchAccessService.canViewCost();

        return inventoryMovementRepository.findAllByProductIdAndBranchIdOrderByCreatedAtDesc(productId, branch.getId())
                .stream()
                .map(m -> new StockCardEntryResponse(
                        m.getId(),
                        m.getProductId(),
                        m.getBranchId(),
                        m.getMovementType(),
                        m.getReferenceType(),
                        m.getReferenceId(),
                        m.getUnitQuantity(),
                        m.getConversionRate(),
                        m.getBaseQuantity(),
                        canViewCost ? m.getBaseUnitCost() : null,
                        m.getBalanceAfter(),
                        m.getNote(),
                        m.getCreatedBy(),
                        m.getCreatedAt()
                ))
                .toList();
    }

    @Override
    public DashboardResponse getDailyDashboard(Long branchId) {
        Set<Long> branchIds = resolveScopeBranchIds(branchId);
        LocalDate today = LocalDate.now();
        LocalDateTime start = today.atStartOfDay();
        LocalDateTime end = today.atTime(LocalTime.MAX);

        List<SaleOrder> orders = branchIds.isEmpty()
                ? List.of()
                : saleOrderRepository.findAllByBranchIdInAndSoldAtBetweenOrderBySoldAtDesc(branchIds, start, end);
        List<ReturnOrder> returns = branchIds.isEmpty()
                ? List.of()
                : returnOrderRepository.findAllByBranchIdInAndCreatedAtBetweenOrderByCreatedAtDesc(branchIds, start, end);

        long completedCount = 0;
        long cancelledCount = 0;
        long grossSales = 0;
        for (SaleOrder o : orders) {
            if (o.getStatus() == SaleOrderStatus.CANCELLED) {
                cancelledCount++;
            } else {
                completedCount++;
                grossSales += o.getTotalPayable();
            }
        }

        long totalRefunds = returns.stream().mapToLong(ReturnOrder::getTotalRefund).sum();

        long lowStockCount = 0;
        long outOfStockCount = 0;
        for (Long bId : branchIds) {
            for (ProductInventory inv : productInventoryRepository.findAllByBranchId(bId)) {
                if (inv.getQuantityOnHand().compareTo(BigDecimal.ZERO) <= 0) {
                    outOfStockCount++;
                } else if (inv.getLowStockThreshold() != null
                        && inv.getQuantityOnHand().compareTo(inv.getLowStockThreshold()) <= 0) {
                    lowStockCount++;
                }
            }
        }

        List<WorkShiftResponse> over24h = workShiftService.findOver24HourOpenShifts().stream()
                .filter(s -> branchIds.contains(s.branchId()))
                .toList();

        return new DashboardResponse(
                today,
                completedCount,
                cancelledCount,
                returns.size(),
                grossSales,
                totalRefunds,
                grossSales - totalRefunds,
                lowStockCount,
                outOfStockCount,
                over24h
        );
    }

    @Override
    public SalesReportResponse getSalesReport(Long branchId, LocalDate fromDate, LocalDate toDate) {
        Set<Long> branchIds = resolveScopeBranchIds(branchId);
        LocalDateTime start = fromDate.atStartOfDay();
        LocalDateTime end = toDate.atTime(LocalTime.MAX);

        List<SaleOrder> orders = branchIds.isEmpty()
                ? List.of()
                : saleOrderRepository.findAllByBranchIdInAndSoldAtBetweenOrderBySoldAtDesc(branchIds, start, end);
        List<ReturnOrder> returns = branchIds.isEmpty()
                ? List.of()
                : returnOrderRepository.findAllByBranchIdInAndCreatedAtBetweenOrderByCreatedAtDesc(branchIds, start, end);

        long completedCount = 0;
        long cancelledCount = 0;
        long subtotal = 0;
        long orderDiscounts = 0;
        long totalTax = 0;
        long totalRounding = 0;
        long grossSales = 0;

        Map<String, Long> paymentTotals = new LinkedHashMap<>();
        Map<LocalDate, long[]> dailyAgg = new TreeMap<>();

        for (SaleOrder o : orders) {
            if (o.getStatus() == SaleOrderStatus.CANCELLED) {
                cancelledCount++;
                continue;
            }
            completedCount++;
            subtotal += o.getSubtotal();
            orderDiscounts += o.getOrderDiscountAmount();
            totalTax += o.getTotalTax();
            totalRounding += o.getRoundingAmount();
            grossSales += o.getTotalPayable();

            LocalDate day = o.getSoldAt().toLocalDate();
            long[] bucket = dailyAgg.computeIfAbsent(day, d -> new long[3]);
            bucket[0] += 1;
            bucket[1] += o.getTotalPayable();

            for (SaleOrderPayment p : saleOrderPaymentRepository.findAllByOrderIdOrderByIdAsc(o.getId())) {
                long netAmount = p.getMethod().name().equals("CASH")
                        ? Math.max(0L, p.getAmount() - o.getChangeAmount())
                        : p.getAmount();
                paymentTotals.merge(p.getMethod().name(), netAmount, Long::sum);
            }
        }

        long totalRefunds = 0;
        for (ReturnOrder r : returns) {
            totalRefunds += r.getTotalRefund();
            LocalDate day = r.getCreatedAt().toLocalDate();
            long[] bucket = dailyAgg.computeIfAbsent(day, d -> new long[3]);
            bucket[2] += r.getTotalRefund();
        }

        List<SalesReportResponse.DailySummary> dailyList = dailyAgg.entrySet().stream()
                .map(e -> new SalesReportResponse.DailySummary(
                        e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2], e.getValue()[1] - e.getValue()[2]))
                .toList();

        return new SalesReportResponse(
                fromDate,
                toDate,
                completedCount,
                cancelledCount,
                returns.size(),
                subtotal,
                orderDiscounts,
                totalTax,
                totalRounding,
                grossSales,
                totalRefunds,
                grossSales - totalRefunds,
                paymentTotals,
                dailyList
        );
    }

    @Override
    public List<TopProductReportResponse> getTopSellingProducts(Long branchId, LocalDate fromDate, LocalDate toDate, int limit) {
        Set<Long> branchIds = resolveScopeBranchIds(branchId);
        if (branchIds.isEmpty()) {
            return List.of();
        }
        LocalDateTime start = fromDate.atStartOfDay();
        LocalDateTime end = toDate.atTime(LocalTime.MAX);

        List<Long> validOrderIds = saleOrderRepository
                .findAllByBranchIdInAndSoldAtBetweenOrderBySoldAtDesc(branchIds, start, end)
                .stream()
                .filter(o -> o.getStatus() != SaleOrderStatus.CANCELLED)
                .map(SaleOrder::getId)
                .toList();

        if (validOrderIds.isEmpty()) {
            return List.of();
        }

        List<SaleOrderItem> items = saleOrderItemRepository.findAllByOrderIdIn(validOrderIds);

        Map<Long, ProductSalesAgg> aggMap = new HashMap<>();
        for (SaleOrderItem item : items) {
            BigDecimal netQty = item.getQuantity().subtract(item.getReturnedQuantity());
            BigDecimal netBaseQty = netQty.multiply(BigDecimal.valueOf(item.getConversionRate()));
            long netRev = item.getLineRefundableTotal() - item.getRefundedAmount();

            ProductSalesAgg agg = aggMap.computeIfAbsent(
                    item.getProductId(),
                    k -> new ProductSalesAgg(item.getProductId(), item.getProductSku(), item.getProductName()));
            agg.baseQty = agg.baseQty.add(netBaseQty);
            agg.netRevenue += netRev;
        }

        return aggMap.values().stream()
                .sorted(Comparator.comparingLong((ProductSalesAgg a) -> a.netRevenue).reversed())
                .limit(Math.max(1, limit))
                .map(a -> new TopProductReportResponse(a.productId, a.sku, a.name, a.baseQty, a.netRevenue))
                .toList();
    }

    @Override
    public StockReportResponse getStockReport(Long branchId, LocalDate fromDate, LocalDate toDate) {
        Branch branch = branchAccessService.resolveAndVerifyBranchForRequest(branchId);
        boolean canViewCost = branchAccessService.canViewCost();
        LocalDateTime start = fromDate.atStartOfDay();
        LocalDateTime end = toDate.atTime(LocalTime.MAX);

        List<ProductInventory> invs = productInventoryRepository.findAllByBranchId(branch.getId());
        Map<Long, BigDecimal> reservedMap = reservedStockProvider.getReservedQuantitiesByBranch(branch.getId());
        Map<Long, Product> productMap = loadProductMap(invs.stream().map(ProductInventory::getProductId).toList());

        List<StockReportResponse.Item> reportItems = new ArrayList<>(invs.size());
        long totalValue = 0L;

        for (ProductInventory inv : invs) {
            Long productId = inv.getProductId();
            Product p = productMap.get(productId);
            List<InventoryMovement> movements = inventoryMovementRepository
                    .findAllByProductIdAndBranchIdOrderByCreatedAtDesc(productId, branch.getId());

            BigDecimal totalIn = BigDecimal.ZERO;
            BigDecimal totalOut = BigDecimal.ZERO;
            BigDecimal netAfterEnd = BigDecimal.ZERO;

            for (InventoryMovement m : movements) {
                LocalDateTime t = m.getCreatedAt();
                if (t == null) {
                    continue;
                }
                if (t.isAfter(end)) {
                    netAfterEnd = netAfterEnd.add(m.getBaseQuantity());
                } else if (!t.isBefore(start)) {
                    if (m.getBaseQuantity().compareTo(BigDecimal.ZERO) >= 0) {
                        totalIn = totalIn.add(m.getBaseQuantity());
                    } else {
                        totalOut = totalOut.add(m.getBaseQuantity().abs());
                    }
                }
            }

            BigDecimal closingOnHand = inv.getQuantityOnHand().subtract(netAfterEnd);
            BigDecimal openingQty = closingOnHand.subtract(totalIn).add(totalOut);
            BigDecimal reserved = reservedMap.getOrDefault(productId, BigDecimal.ZERO);
            BigDecimal available = closingOnHand.subtract(reserved);

            Long avgCost = canViewCost ? inv.getAverageCost().setScale(0, RoundingMode.HALF_UP).longValue() : null;
            Long closingValue = canViewCost
                    ? closingOnHand.multiply(BigDecimal.valueOf(avgCost)).setScale(0, RoundingMode.HALF_UP).longValue()
                    : null;
            if (closingValue != null) {
                totalValue += closingValue;
            }

            reportItems.add(new StockReportResponse.Item(
                    productId,
                    p != null ? p.getSku() : null,
                    p != null ? p.getName() : null,
                    openingQty,
                    totalIn,
                    totalOut,
                    closingOnHand,
                    reserved,
                    available,
                    avgCost,
                    closingValue
            ));
        }

        return new StockReportResponse(
                fromDate,
                toDate,
                branch.getId(),
                canViewCost ? totalValue : null,
                reportItems
        );
    }

    private Set<Long> resolveScopeBranchIds(Long requestedBranchId) {
        if (requestedBranchId != null) {
            Branch b = branchAccessService.resolveAndVerifyBranchForRequest(requestedBranchId);
            return Set.of(b.getId());
        }
        return branchAccessService.getAccessibleBranchIds();
    }

    private Map<Long, Product> loadProductMap(List<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        return productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
    }

    private static final class ProductSalesAgg {
        final Long productId;
        final String sku;
        final String name;
        BigDecimal baseQty = BigDecimal.ZERO;
        long netRevenue = 0L;

        ProductSalesAgg(Long productId, String sku, String name) {
            this.productId = productId;
            this.sku = sku;
            this.name = name;
        }
    }
}
