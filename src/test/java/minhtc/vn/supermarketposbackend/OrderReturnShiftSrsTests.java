package minhtc.vn.supermarketposbackend;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import minhtc.vn.supermarketposbackend.dto.request.*;
import minhtc.vn.supermarketposbackend.dto.response.*;
import minhtc.vn.supermarketposbackend.entity.*;
import minhtc.vn.supermarketposbackend.enums.*;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.*;
import minhtc.vn.supermarketposbackend.service.impl.ReturnOrderServiceImpl;
import minhtc.vn.supermarketposbackend.service.impl.SaleOrderServiceImpl;
import minhtc.vn.supermarketposbackend.service.impl.WorkShiftServiceImpl;
import minhtc.vn.supermarketposbackend.util.OrderPricingEngine;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderReturnShiftSrsTests {

    @Mock private SaleOrderRepository saleOrderRepository;
    @Mock private SaleOrderItemRepository saleOrderItemRepository;
    @Mock private SaleOrderPaymentRepository saleOrderPaymentRepository;
    @Mock private ReturnOrderRepository returnOrderRepository;
    @Mock private ReturnOrderItemRepository returnOrderItemRepository;
    @Mock private ProductRepository productRepository;
    @Mock private ProductUnitRepository productUnitRepository;
    @Mock private UnitRepository unitRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private StoreConfigService storeConfigService;
    @Mock private BranchAccessService branchAccessService;
    @Mock private WorkShiftService workShiftService;
    @Mock private StockLedgerService stockLedgerService;
    @Mock private DocumentSequenceService documentSequenceService;
    @Mock private IdempotencyService idempotencyService;
    @Mock private DefectiveDisposalCreator defectiveDisposalCreator;
    @Mock private ObjectMapper objectMapper;

    @InjectMocks
    private SaleOrderServiceImpl saleOrderService;

    @Mock private WorkShiftRepository workShiftRepository;
    @Mock private BranchRepository branchRepository;

    @InjectMocks
    private WorkShiftServiceImpl workShiftServiceImpl;

    @Mock private IdempotencyRecordRepository idempotencyRecordRepository;

    @Test
    void ac09_pricingExample74_noVatRounding1000_returns59000AndExactAllocation() {
        // AC-09: Sữa 3 hộp x 15.500 đ giảm 10%, Bánh 1 gói x 22.000 đ, giảm đơn 5.000 đ, không thuế, làm tròn 1.000 đ
        OrderPricingEngine.OrderCalculation calc = OrderPricingEngine.calculate(
                List.of(
                        new OrderPricingEngine.LineInput(BigDecimal.valueOf(3), 15_500L, DiscountType.PERCENT, 10L, 0),
                        new OrderPricingEngine.LineInput(BigDecimal.ONE, 22_000L, null, 0L, 0)
                ),
                DiscountType.AMOUNT,
                5_000L,
                VatMode.NOT_APPLICABLE,
                1000
        );

        assertEquals(63_850L, calc.subtotal());
        assertEquals(5_000L, calc.orderDiscountAmount());
        // Phân bổ giảm đơn: 3.277 cho Sữa, 1.723 cho Bánh
        assertEquals(3_277L, calc.lines().get(0).allocatedOrderDiscount());
        assertEquals(38_573L, calc.lines().get(0).lineAfterAllocation());
        assertEquals(1_723L, calc.lines().get(1).allocatedOrderDiscount());
        assertEquals(20_277L, calc.lines().get(1).lineAfterAllocation());
        assertEquals(58_850L, calc.totalBeforeRounding());
        assertEquals(150L, calc.roundingAmount());
        assertEquals("Làm tròn +150 đ", calc.roundingLabel());
        assertEquals(59_000L, calc.totalPayable());
    }

    @Test
    void ac10_sameOrderWithExcludedVat10Percent_returnsTax3857And2028AndPayable65000() {
        // AC-10: Cùng đơn ví dụ 7.4, giá chưa gồm thuế 10% -> thuế 3.857 + 2.028, khách cần trả 65.000 đ
        OrderPricingEngine.OrderCalculation calc = OrderPricingEngine.calculate(
                List.of(
                        new OrderPricingEngine.LineInput(BigDecimal.valueOf(3), 15_500L, DiscountType.PERCENT, 10L, 10),
                        new OrderPricingEngine.LineInput(BigDecimal.ONE, 22_000L, null, 0L, 10)
                ),
                DiscountType.AMOUNT,
                5_000L,
                VatMode.EXCLUDED,
                1000
        );

        assertEquals(3_857L, calc.lines().get(0).taxAmount());
        assertEquals(2_028L, calc.lines().get(1).taxAmount());
        assertEquals(5_885L, calc.totalTax());
        assertEquals(64_735L, calc.totalBeforeRounding());
        assertEquals(65_000L, calc.totalPayable());
    }

    @Test
    void ac04_getOrderFromAnotherBranch_returns404NotFound() {
        // AC-04: QL CN Minh (Q.7) gọi GET /orders/{id} của đơn ở Q.3 -> 404 NOT_FOUND
        SaleOrder orderQ3 = SaleOrder.builder().id(99L).code("HD000099").branchId(3L).build();
        when(saleOrderRepository.findById(99L)).thenReturn(Optional.of(orderQ3));
        doThrow(new CommonException(CommonErrorCode.NOT_FOUND))
                .when(branchAccessService).assertRecordBranchAccessibleOrNotFound(3L);

        CommonException ex = assertThrows(CommonException.class, () -> saleOrderService.findById(99L));
        assertEquals(CommonErrorCode.NOT_FOUND, ex.getErrorCode());
    }

    @Test
    void ac11_checkoutExceedingAvailableStock_throwsInsufficientStock() {
        Branch b1 = Branch.builder().id(1L).code("CN01").name("Q.7").build();
        Product milk = Product.builder().id(10L).sku("SP000010").name("Sữa tươi")
                .allowFractionalSale(false).trackInventory(true).active(true).build();
        ProductUnit pu = ProductUnit.builder().id(100L).productId(10L).unitId(1L)
                .salePrice(15_500L).conversionRate(1).isBaseUnit(true).active(true).build();
        StoreConfig store = StoreConfig.builder().id(1L).name("Shop").allowNegativeStock(false)
                .vatMode(VatMode.NOT_APPLICABLE).roundingUnit(0).requireShiftOpen(false).build();

        when(branchAccessService.resolveAndVerifyBranchForRequest(1L)).thenReturn(b1);
        when(workShiftService.requireOpenShift(1L, false)).thenReturn(null);
        when(storeConfigService.getOrCreateEntity()).thenReturn(store);
        when(productRepository.findById(10L)).thenReturn(Optional.of(milk));
        when(productUnitRepository.findById(100L)).thenReturn(Optional.of(pu));
        when(unitRepository.findById(1L)).thenReturn(Optional.of(Unit.builder().id(1L).name("Hộp").build()));
        when(stockLedgerService.getAvailableQuantity(1L, 10L)).thenReturn(BigDecimal.ZERO);

        SaleOrderCreateRequest req = new SaleOrderCreateRequest(
                1L, null,
                List.of(new SaleOrderCreateRequest.ItemRequest(10L, 100L, BigDecimal.valueOf(2), null, null, 0L, 0)),
                null, 0L, null,
                List.of(new SaleOrderCreateRequest.PaymentRequest(PaymentMethod.CASH, 31_000L, null)),
                null, null, null
        );

        CommonException ex = assertThrows(CommonException.class,
                () -> saleOrderService.createOrderWithCredit(req, 0L, true));
        assertEquals(CommonErrorCode.INSUFFICIENT_STOCK, ex.getErrorCode());
        verify(stockLedgerService).lockBranchInventories(1L, List.of(10L));
    }

    @Test
    void ac12_idempotencyService_replaysFirstResultWithoutCreatingSecondOrder() throws Exception {
        // AC-12: Bấm Hoàn tất hai lần cùng idempotency_key -> chỉ tạo 1 hóa đơn, lần hai trả đúng hóa đơn đó
        ObjectMapper realMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        IdempotencyService realIdem = new IdempotencyService(idempotencyRecordRepository, realMapper);

        AtomicInteger calls = new AtomicInteger(0);
        when(idempotencyRecordRepository.findByIdempotencyKeyAndEndpoint("uuid-123", "POST:/api/v1/orders"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(IdempotencyRecord.builder()
                        .idempotencyKey("uuid-123")
                        .endpoint("POST:/api/v1/orders")
                        .responseBody("{\"code\":\"HD000001\"}")
                        .createdAt(LocalDateTime.now())
                        .expiresAt(LocalDateTime.now().plusHours(24))
                        .build()));

        var first = realIdem.execute("uuid-123", "POST:/api/v1/orders", java.util.Map.class, () -> {
            calls.incrementAndGet();
            return java.util.Map.of("code", "HD000001");
        });
        var second = realIdem.execute("uuid-123", "POST:/api/v1/orders", java.util.Map.class, () -> {
            calls.incrementAndGet();
            return java.util.Map.of("code", "HD000002");
        });

        assertEquals(1, calls.get());
        assertEquals("HD000001", first.get("code"));
        assertEquals("HD000001", second.get("code"));
    }

    @Test
    void ac14_and_ac15_partialReturnsThenFinalReturn_exactRoundingAndZeroDrift() {
        // AC-14: Đơn sữa 3 hộp (38.573 đ): trả 1 hộp -> 12.858 đ, trả 2 hộp còn lại -> 25.715 đ (tổng = 38.573 đ)
        // AC-15: Trả nốt bánh (20.277 đ) + làm tròn đơn gốc (+150 đ) -> 20.427 đ (tổng hoàn cả đơn = 59.000 đ)
        ReturnOrderServiceImpl returnService = new ReturnOrderServiceImpl(
                returnOrderRepository, returnOrderItemRepository, saleOrderRepository, saleOrderItemRepository,
                productRepository, branchAccessService, workShiftService, stockLedgerService,
                documentSequenceService, idempotencyService, defectiveDisposalCreator, saleOrderService
        );

        SaleOrder origOrder = SaleOrder.builder()
                .id(1L).code("HD000001").branchId(1L).status(SaleOrderStatus.COMPLETED)
                .roundingAmount(150L).totalPayable(59_000L).totalRefunded(0L).build();
        SaleOrderItem milkItem = SaleOrderItem.builder()
                .id(11L).orderId(1L).productId(10L).productUnitId(100L).productName("Sữa").unitName("Hộp")
                .conversionRate(1).quantity(BigDecimal.valueOf(3)).baseQuantity(BigDecimal.valueOf(3))
                .returnedQuantity(BigDecimal.ZERO).refundedAmount(0L)
                .lineRefundableTotal(38_573L).baseUnitCost(10_000L).build();
        SaleOrderItem cakeItem = SaleOrderItem.builder()
                .id(12L).orderId(1L).productId(20L).productUnitId(200L).productName("Bánh").unitName("Gói")
                .conversionRate(1).quantity(BigDecimal.ONE).baseQuantity(BigDecimal.ONE)
                .returnedQuantity(BigDecimal.ZERO).refundedAmount(0L)
                .lineRefundableTotal(20_277L).baseUnitCost(12_000L).build();
        WorkShift openShift = WorkShift.builder().id(5L).branchId(1L).status(WorkShiftStatus.OPEN).build();

        when(saleOrderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(origOrder));
        when(saleOrderItemRepository.findAllByOrderIdOrderByIdAsc(1L)).thenReturn(List.of(milkItem, cakeItem));
        when(workShiftService.requireOpenShift(1L, true)).thenReturn(openShift);
        when(documentSequenceService.nextCode(1L, DocumentType.RETURN)).thenReturn("TH000001", "TH000002", "TH000003");
        when(returnOrderRepository.save(any(ReturnOrder.class))).thenAnswer(inv -> {
            ReturnOrder r = inv.getArgument(0);
            if (r.getId() == null) r.setId(100L);
            return r;
        });
        when(returnOrderItemRepository.save(any(ReturnOrderItem.class))).thenAnswer(inv -> inv.getArgument(0));
        when(productRepository.findById(anyLong())).thenReturn(Optional.of(Product.builder().trackInventory(true).build()));
        when(idempotencyService.execute(isNull(), anyString(), eq(ReturnOrderResponse.class), any()))
                .thenAnswer(inv -> ((java.util.function.Supplier<?>) inv.getArgument(3)).get());

        // Lần 1: Trả 1 hộp sữa
        ReturnOrderResponse r1 = returnService.createReturn(new ReturnOrderCreateRequest(
                1L, null, 1L,
                List.of(new ReturnOrderCreateRequest.ReturnItemRequest(11L, BigDecimal.ONE, false)),
                "Khách trả 1 hộp", null
        ));
        assertEquals(12_858L, r1.itemsRefundTotal());
        assertEquals(0L, r1.roundingRefundAmount());
        assertEquals(12_858L, r1.totalRefund());
        assertEquals(SaleOrderStatus.PARTIALLY_RETURNED, origOrder.getStatus());

        // Lần 2: Trả 2 hộp sữa còn lại
        ReturnOrderResponse r2 = returnService.createReturn(new ReturnOrderCreateRequest(
                1L, null, 1L,
                List.of(new ReturnOrderCreateRequest.ReturnItemRequest(11L, BigDecimal.valueOf(2), false)),
                "Khách trả nốt sữa", null
        ));
        assertEquals(25_715L, r2.itemsRefundTotal());
        assertEquals(0L, r2.roundingRefundAmount());
        assertEquals(38_573L, r1.totalRefund() + r2.totalRefund());

        // Lần 3: Trả nốt bánh (đánh dấu lỗi -> tự tạo phiếu xuất hủy!)
        when(defectiveDisposalCreator.createPendingDisposalFromReturn(eq(1L), anyLong(), eq("TH000003"), anyList()))
                .thenReturn(888L);
        ReturnOrderResponse r3 = returnService.createReturn(new ReturnOrderCreateRequest(
                1L, null, 1L,
                List.of(new ReturnOrderCreateRequest.ReturnItemRequest(12L, BigDecimal.ONE, true)),
                "Bánh bị hỏng", null
        ));
        assertEquals(20_277L, r3.itemsRefundTotal());
        assertEquals(150L, r3.roundingRefundAmount());
        assertEquals(20_427L, r3.totalRefund());
        assertEquals(888L, r3.autoDisposalNoteId());
        assertEquals(SaleOrderStatus.FULLY_RETURNED, origOrder.getStatus());
        assertEquals(59_000L, origOrder.getTotalRefunded());
    }

    @Test
    void ac16_cancelOrderThatHasReturns_throwsOrderNotCancellable() {
        // AC-16: Đơn đã có phiếu trả -> QL CN hủy đơn -> 409 ORDER_NOT_CANCELLABLE
        SaleOrder partialOrder = SaleOrder.builder()
                .id(1L).code("HD000001").branchId(1L).status(SaleOrderStatus.PARTIALLY_RETURNED).build();
        when(saleOrderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(partialOrder));

        CommonException ex = assertThrows(CommonException.class,
                () -> saleOrderService.cancelOrder(1L, new ReasonRequest("Hủy thử")));
        assertEquals(CommonErrorCode.ORDER_NOT_CANCELLABLE, ex.getErrorCode());
    }

    @Test
    void ac17_closeShiftWithVariance_calculatesMinus1142AndRequiresNote() {
        // AC-17: Đầu ca 500.000 đ; thu tiền mặt 59.000 đ; hoàn 12.858 đ -> dự kiến 546.142 đ; đếm 545.000 đ -> lệch -1.142 đ, bắt buộc ghi chú
        Employee cashier = Employee.builder().id(7L).username("hoa").name("Hoa").build();
        WorkShift shift = WorkShift.builder()
                .id(10L).branchId(1L).employeeId(7L).openedBy("hoa").status(WorkShiftStatus.OPEN)
                .openingCash(500_000L).cashSalesNet(59_000L).cashRefunds(12_858L).expectedCash(546_142L)
                .openedAt(LocalDateTime.now().minusHours(4)).version(0L).build();

        when(workShiftRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(shift));
        when(branchAccessService.getCurrentEmployeeOrThrow()).thenReturn(cashier);

        // Thiếu ghi chú khi lệch -> 422 SHIFT_CLOSE_NOTE_REQUIRED
        CommonException ex = assertThrows(CommonException.class,
                () -> workShiftServiceImpl.closeShift(10L, new ShiftCloseRequest(545_000L, "   ", 0L)));
        assertEquals(CommonErrorCode.SHIFT_CLOSE_NOTE_REQUIRED, ex.getErrorCode());

        // Có ghi chú -> đóng ca thành công với đúng dự kiến 546.142 đ & chênh lệch -1.142 đ
        when(workShiftRepository.save(any(WorkShift.class))).thenAnswer(inv -> inv.getArgument(0));
        when(branchRepository.findById(1L)).thenReturn(Optional.of(Branch.builder().id(1L).code("CN01").name("Q.7").build()));

        WorkShiftResponse closed = workShiftServiceImpl.closeShift(
                10L, new ShiftCloseRequest(545_000L, "Lệch tiền lẻ", 0L));
        assertEquals(WorkShiftStatus.CLOSED, closed.status());
        assertEquals(546_142L, closed.expectedCash());
        assertEquals(-1_142L, closed.cashDifference());
    }
}
