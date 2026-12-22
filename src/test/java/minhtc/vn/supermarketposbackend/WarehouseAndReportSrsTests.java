package minhtc.vn.supermarketposbackend;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import minhtc.vn.supermarketposbackend.dto.request.ReasonRequest;
import minhtc.vn.supermarketposbackend.dto.response.SalesReportResponse;
import minhtc.vn.supermarketposbackend.dto.response.StockAvailabilityResponse;
import minhtc.vn.supermarketposbackend.dto.response.StocktakeResponse;
import minhtc.vn.supermarketposbackend.entity.*;
import minhtc.vn.supermarketposbackend.enums.*;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.*;
import minhtc.vn.supermarketposbackend.service.impl.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WarehouseAndReportSrsTests {

    @Mock private EntityManager entityManager;
    @Mock private ProductInventoryRepository productInventoryRepository;
    @Mock private InventoryMovementRepository inventoryMovementRepository;
    @Mock private ReservedStockProvider reservedStockProvider;

    @InjectMocks
    private StockLedgerServiceImpl stockLedgerService;

    @Mock private StocktakeRepository stocktakeRepository;
    @Mock private StocktakeItemRepository stocktakeItemRepository;
    @Mock private ProductRepository productRepository;
    @Mock private BranchAccessService branchAccessService;
    @Mock private StockLedgerService stockLedgerServiceMock;
    @Mock private DocumentSequenceService documentSequenceService;
    @Mock private IdempotencyService idempotencyService;

    @InjectMocks
    private StocktakeServiceImpl stocktakeService;

    @Mock private PurchaseReceiptRepository purchaseReceiptRepository;
    @Mock private PurchaseReceiptItemRepository purchaseReceiptItemRepository;
    @Mock private SupplierRepository supplierRepository;
    @Mock private ProductUnitRepository productUnitRepository;
    @Mock private UnitRepository unitRepository;

    @InjectMocks
    private PurchaseReceiptServiceImpl purchaseReceiptService;

    @Mock private DisposalNoteRepository disposalNoteRepository;
    @Mock private DisposalNoteItemRepository disposalNoteItemRepository;

    @InjectMocks
    private DisposalNoteServiceImpl disposalNoteService;

    @Mock private SaleOrderRepository saleOrderRepository;
    @Mock private SaleOrderItemRepository saleOrderItemRepository;
    @Mock private SaleOrderPaymentRepository saleOrderPaymentRepository;
    @Mock private ReturnOrderRepository returnOrderRepository;
    @Mock private ReturnOrderItemRepository returnOrderItemRepository;
    @Mock private WorkShiftService workShiftService;

    @InjectMocks
    private ReportAndStockQueryServiceImpl reportAndStockQueryService;

    @Test
    void ac13_movingWeightedAverageCost_10At8000Plus20At9500_equals9000AndBalance30() {
        // AC-13: Tồn 10 hộp giá vốn 8.000 đ | hoàn tất phiếu nhập 20 hộp giá 9.500 đ | giá vốn mới 9.000 đ, tồn sau 30
        long newCost = stockLedgerService.calculateMovingAverageCost(
                BigDecimal.valueOf(10), 8_000L, BigDecimal.valueOf(20), BigDecimal.valueOf(9_500)
        );
        assertEquals(9_000L, newCost);

        // Kiểm tra tồn âm hoặc bằng 0 -> giá vốn mới = giá nhập (Mục 8.4)
        long costWhenNegativeStock = stockLedgerService.calculateMovingAverageCost(
                BigDecimal.valueOf(-5), 8_000L, BigDecimal.valueOf(10), BigDecimal.valueOf(9_500)
        );
        assertEquals(9_500L, costWhenNegativeStock);

        // Kiểm tra tính ngược giá vốn khi hủy phiếu nhập (Mục 8.4):
        // Tồn 30 giá vốn 9.000, hủy phiếu 20 giá 9.500 -> (270.000 - 190.000) / 10 = 8.000 đ
        long reverseCost = stockLedgerService.calculateReverseAverageCost(
                BigDecimal.valueOf(30), 9_000L, BigDecimal.valueOf(20), BigDecimal.valueOf(9_500)
        );
        assertEquals(8_000L, reverseCost);

        // Mẫu số <= 0 -> giữ nguyên giá vốn hiện tại
        long reverseZeroRem = stockLedgerService.calculateReverseAverageCost(
                BigDecimal.valueOf(20), 9_000L, BigDecimal.valueOf(20), BigDecimal.valueOf(9_500)
        );
        assertEquals(9_000L, reverseZeroRem);
    }

    @Test
    void ac08_stocktakeSelfApproval_throwsSelfApprovalDenied() {
        // AC-08: Tuấn lập phiếu kiểm kê -> Tuấn tự duyệt chính phiếu đó -> 403 SELF_APPROVAL_DENIED
        Stocktake st = Stocktake.builder().id(1L).code("KK000001").branchId(1L).status(StocktakeStatus.COUNTING).build();
        st.setCreatedBy("tuan");
        when(stocktakeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(st));
        doThrow(new CommonException(CommonErrorCode.SELF_APPROVAL_DENIED))
                .when(branchAccessService).assertNotSelfApproval("tuan");

        CommonException ex = assertThrows(CommonException.class, () -> stocktakeService.approve(1L));
        assertEquals(CommonErrorCode.SELF_APPROVAL_DENIED, ex.getErrorCode());
    }

    @Test
    void stocktakeApprove_comparesCountedAgainstOnHandAtApprovalTime() {
        // Mục 8.4: Kiểm kê so số đếm với tồn thực tại lúc duyệt (VD: đếm 18, tồn thực lúc duyệt 20 -> chênh lệch -2)
        Stocktake st = Stocktake.builder().id(2L).code("KK000002").branchId(1L).status(StocktakeStatus.COUNTING).build();
        st.setCreatedBy("tuan");
        StocktakeItem item = StocktakeItem.builder().id(20L).stocktakeId(2L).productId(10L)
                .productName("Sữa").countedBaseQuantity(BigDecimal.valueOf(18)).build();

        when(stocktakeRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(st));
        when(stocktakeItemRepository.findAllByStocktakeIdOrderByIdAsc(2L)).thenReturn(List.of(item));
        when(stockLedgerServiceMock.getOnHandQuantity(1L, 10L)).thenReturn(BigDecimal.valueOf(20));
        when(stockLedgerServiceMock.getCurrentAverageCost(10L)).thenReturn(8_000L);
        when(branchAccessService.getCurrentUsername()).thenReturn("minh");
        when(branchAccessService.canViewCost()).thenReturn(true);
        when(stocktakeRepository.save(any(Stocktake.class))).thenAnswer(inv -> inv.getArgument(0));

        StocktakeResponse res = stocktakeService.approve(2L);
        assertEquals(StocktakeStatus.BALANCED, res.status());
        assertEquals(BigDecimal.valueOf(20), res.items().getFirst().systemBaseQuantity());
        assertEquals(BigDecimal.valueOf(-2), res.items().getFirst().varianceBaseQuantity());
        verify(stockLedgerServiceMock).recordStocktakeAdjustment(eq(1L), eq(10L), eq(BigDecimal.valueOf(-2)), eq("KK000002"), anyString());
    }

    @Test
    void purchaseCancel_whenAvailableStockIsLessThanReceiptQty_throwsPurchaseCancelBlocked() {
        // Mục 8.4 & 12: Hủy phiếu nhập khi tồn khả dụng không đủ -> 409 PURCHASE_CANCEL_BLOCKED
        PurchaseReceipt receipt = PurchaseReceipt.builder()
                .id(5L).code("PN000005").branchId(1L).supplierId(1L).status(PurchaseReceiptStatus.COMPLETED).build();
        PurchaseReceiptItem item = PurchaseReceiptItem.builder()
                .id(50L).receiptId(5L).productId(10L).productUnitId(100L).productName("Sữa")
                .quantity(BigDecimal.valueOf(20)).conversionRate(1).baseQuantity(BigDecimal.valueOf(20))
                .effectiveBaseUnitCost(BigDecimal.valueOf(9500)).build();

        when(purchaseReceiptRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(receipt));
        when(purchaseReceiptItemRepository.findAllByReceiptIdOrderByIdAsc(5L)).thenReturn(List.of(item));
        when(stockLedgerServiceMock.getAvailableQuantity(1L, 10L)).thenReturn(BigDecimal.valueOf(12));

        CommonException ex = assertThrows(CommonException.class,
                () -> purchaseReceiptService.cancel(5L, new ReasonRequest("Nhập nhầm số lượng")));
        assertEquals(CommonErrorCode.PURCHASE_CANCEL_BLOCKED, ex.getErrorCode());
    }

    @Test
    void disposalSubmit_checksAvailableStockAndTransitionsToPendingApproval() {
        DisposalNote draft = DisposalNote.builder()
                .id(9L).code("XH000009").branchId(1L).status(DisposalNoteStatus.DRAFT).reason("Hết hạn").build();
        DisposalNoteItem item = DisposalNoteItem.builder()
                .id(90L).disposalNoteId(9L).productId(10L).productUnitId(100L).productName("Sữa")
                .unitName("Hộp").conversionRate(1).quantity(BigDecimal.valueOf(5)).baseQuantity(BigDecimal.valueOf(5)).build();

        when(disposalNoteRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(draft));
        when(disposalNoteItemRepository.findAllByDisposalNoteIdOrderByIdAsc(9L)).thenReturn(List.of(item));
        when(stockLedgerServiceMock.getAvailableQuantity(1L, 10L)).thenReturn(BigDecimal.valueOf(10));
        when(disposalNoteRepository.save(any(DisposalNote.class))).thenAnswer(inv -> inv.getArgument(0));

        var res = disposalNoteService.submitForApproval(9L);
        assertEquals(DisposalNoteStatus.PENDING_APPROVAL, res.status());
    }

    @Test
    void fieldLevelSecurity_omitsCostFieldsCompletelyFromJsonWhenNull() throws Exception {
        // Mục 3.5 & AC-03: Thiếu quyền product_cost.view -> bỏ hẳn trường khỏi JSON, không trả null hay 0
        ObjectMapper mapper = new ObjectMapper();
        StockAvailabilityResponse withoutCost = new StockAvailabilityResponse(
                10L, "SP000010", "Sữa", 1L,
                BigDecimal.valueOf(30), BigDecimal.valueOf(5), BigDecimal.valueOf(25),
                BigDecimal.valueOf(5), null, null
        );
        String json = mapper.writeValueAsString(withoutCost);
        assertFalse(json.contains("averageCost"), "averageCost must be omitted from JSON");
        assertFalse(json.contains("stockValue"), "stockValue must be omitted from JSON");
        assertTrue(json.contains("\"availableQuantity\":25"));
    }

    @Test
    void salesReport_computesCogsGrossProfitMarginAndAverageOrderValue() {
        Branch branch = Branch.builder().id(1L).code("CN01").name("Chi nhánh mặc định").build();
        LocalDate today = LocalDate.now();
        LocalDateTime soldAt = today.atTime(10, 0);

        SaleOrder order = SaleOrder.builder()
                .id(100L).code("HD000001").branchId(1L).status(SaleOrderStatus.COMPLETED)
                .subtotal(238_000L).orderDiscountAmount(0L).totalTax(0L).roundingAmount(0L)
                .totalPayable(238_000L).changeAmount(0L).soldAt(soldAt).build();
        SaleOrderItem item = SaleOrderItem.builder()
                .id(101L).orderId(100L).productId(10L).productUnitId(100L)
                .productName("Sữa").unitName("Hộp").conversionRate(1)
                .quantity(BigDecimal.valueOf(2)).baseQuantity(BigDecimal.valueOf(2))
                .baseUnitCost(80_000L).lineRefundableTotal(238_000L).build();
        SaleOrderPayment payment = SaleOrderPayment.builder()
                .id(102L).orderId(100L).method(PaymentMethod.CASH).amount(238_000L).build();

        when(branchAccessService.resolveAndVerifyBranchForRequest(1L)).thenReturn(branch);
        when(branchAccessService.canViewCost()).thenReturn(true);
        when(saleOrderRepository.findAllByBranchIdInAndSoldAtBetweenOrderBySoldAtDesc(any(), any(), any()))
                .thenReturn(List.of(order));
        when(saleOrderItemRepository.findAllByOrderIdIn(any())).thenReturn(List.of(item));
        when(saleOrderPaymentRepository.findAllByOrderIdOrderByIdAsc(100L)).thenReturn(List.of(payment));
        when(returnOrderRepository.findAllByBranchIdInAndCreatedAtBetweenOrderByCreatedAtDesc(any(), any(), any()))
                .thenReturn(List.of());

        SalesReportResponse res = reportAndStockQueryService.getSalesReport(1L, today, today);
        assertEquals(1L, res.completedOrderCount());
        assertEquals(238_000L, res.netRevenue());
        assertEquals(160_000L, res.costOfGoodsSold());
        assertEquals(78_000L, res.grossProfit());
        assertEquals(32.77, res.grossMarginPercent());
        assertEquals(238_000L, res.averageOrderValue());
        assertEquals(1, res.dailyBreakdown().size());
        assertEquals(160_000L, res.dailyBreakdown().getFirst().costOfGoodsSold());
        assertEquals(78_000L, res.dailyBreakdown().getFirst().grossProfit());
    }
}
