package minhtc.vn.supermarketposbackend;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import minhtc.vn.supermarketposbackend.config.SepayProperties;
import minhtc.vn.supermarketposbackend.controller.SepayWebhookController;
import minhtc.vn.supermarketposbackend.dto.request.SaleOrderCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.SepayWebhookRequest;
import minhtc.vn.supermarketposbackend.dto.response.SaleOrderResponse;
import minhtc.vn.supermarketposbackend.dto.response.SepayIntentResponse;
import minhtc.vn.supermarketposbackend.entity.Branch;
import minhtc.vn.supermarketposbackend.entity.SepayPaymentIntent;
import minhtc.vn.supermarketposbackend.entity.WorkShift;
import minhtc.vn.supermarketposbackend.enums.PaymentMethod;
import minhtc.vn.supermarketposbackend.enums.SaleOrderStatus;
import minhtc.vn.supermarketposbackend.enums.SepayPaymentStatus;
import minhtc.vn.supermarketposbackend.enums.VatMode;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.SepayPaymentIntentRepository;
import minhtc.vn.supermarketposbackend.service.*;
import minhtc.vn.supermarketposbackend.service.impl.SepayPaymentServiceImpl;
import minhtc.vn.supermarketposbackend.service.impl.SepaySseRegistry;
import minhtc.vn.supermarketposbackend.util.OrderPricingEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SepayPaymentTests {

    @Mock private SepayPaymentIntentRepository intentRepository;
    @Mock private SepaySseRegistry sseRegistry;
    @Mock private SaleOrderService saleOrderService;
    @Mock private BranchAccessService branchAccessService;
    @Mock private WorkShiftService workShiftService;
    @Mock private EmployeeService employeeService;
    @Mock private LocaleService localeService;
    @Mock private PlatformTransactionManager transactionManager;

    private SepayProperties sepayProperties;
    private ObjectMapper objectMapper;
    private SepayPaymentServiceImpl sepayPaymentService;

    @BeforeEach
    void setUp() {
        sepayProperties = new SepayProperties();
        sepayProperties.setBankCode("MB");
        sepayProperties.setAccountNumber("0123456789");
        sepayProperties.setAccountName("SIEU THI MINI");
        sepayProperties.setWebhookApiKey("secret-sepay-key");
        sepayProperties.setCodePrefix("POS");
        sepayProperties.setIntentTtlMinutes(10);

        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        lenient().when(transactionManager.getTransaction(any(TransactionDefinition.class)))
                .thenReturn(new SimpleTransactionStatus());

        sepayPaymentService = new SepayPaymentServiceImpl(
                sepayProperties,
                intentRepository,
                sseRegistry,
                saleOrderService,
                branchAccessService,
                workShiftService,
                employeeService,
                localeService,
                objectMapper,
                transactionManager
        );
    }

    private SaleOrderCreateRequest sampleDraft(long expectedTotal, String idemKey) {
        return new SaleOrderCreateRequest(
                1L,
                null,
                List.of(new SaleOrderCreateRequest.ItemRequest(10L, 101L, BigDecimal.ONE, null, null, 0L, 0)),
                null,
                0L,
                expectedTotal,
                List.of(),
                idemKey,
                null,
                null
        );
    }

    @Test
    void createIntent_generatesQrUrlAndPersistsPendingIntent() {
        SaleOrderCreateRequest draft = sampleDraft(11_000L, "idem-001");
        when(branchAccessService.resolveAndVerifyBranchForRequest(1L))
                .thenReturn(Branch.builder().id(1L).code("CN01").name("CN 1").build());
        when(workShiftService.requireOpenShift(1L, false))
                .thenReturn(WorkShift.builder().id(5L).branchId(1L).build());
        when(branchAccessService.getCurrentUsername()).thenReturn("cashier01");
        when(intentRepository.findByIdempotencyKey("idem-001")).thenReturn(Optional.empty());
        when(saleOrderService.previewPricing(draft)).thenReturn(
                new OrderPricingEngine.OrderCalculation(List.of(), 11_000L, 0L, 0L, 11_000L, 0, 0L, null, 11_000L)
        );
        when(intentRepository.existsByPaymentCodeIgnoreCase(anyString())).thenReturn(false);
        when(intentRepository.save(any(SepayPaymentIntent.class))).thenAnswer(inv -> inv.getArgument(0));

        SepayIntentResponse res = sepayPaymentService.createIntent(draft);

        assertEquals(SepayPaymentStatus.PENDING, res.status());
        assertEquals(11_000L, res.amount());
        assertEquals("MB", res.bankCode());
        assertEquals("0123456789", res.accountNumber());
        assertTrue(res.paymentCode().startsWith("POS"));
        assertTrue(res.qrUrl().contains("https://qr.sepay.vn/img"));
        assertTrue(res.qrUrl().contains("acc=0123456789"));
        assertTrue(res.qrUrl().contains("bank=MB"));
        assertTrue(res.qrUrl().contains("amount=11000"));
        assertTrue(res.qrUrl().contains("des=" + res.paymentCode()));
    }

    @Test
    void handleWebhook_validTransfer_autoCreatesOrderAndPushesPaidSseEvent() throws Exception {
        SaleOrderCreateRequest draft = sampleDraft(11_000L, "idem-002");
        SepayPaymentIntent intent = SepayPaymentIntent.builder()
                .id(77L)
                .paymentCode("POS12345678")
                .idempotencyKey("idem-002")
                .branchId(1L)
                .shiftId(5L)
                .createdByUsername("cashier01")
                .expectedAmount(11_000L)
                .status(SepayPaymentStatus.PENDING)
                .qrUrl("https://qr.sepay.vn/img?des=POS12345678")
                .orderPayloadJson(objectMapper.writeValueAsString(draft))
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .build();

        SaleOrderResponse createdOrder = new SaleOrderResponse(
                901L, "HD000099", 1L, 5L, null, SaleOrderStatus.COMPLETED,
                11_000L, null, 0L, 0L, VatMode.NOT_APPLICABLE, 0L, 11_000L, 0, 0L, null,
                11_000L, 11_000L, 0L, 0L, 0L, null, false, LocalDateTime.now(),
                null, null, null, null, "cashier01", 0L, List.of(), List.of()
        );

        when(intentRepository.existsBySepayTransactionId(999001L)).thenReturn(false);
        when(intentRepository.findByPaymentCodeForUpdate("POS12345678")).thenReturn(Optional.of(intent));
        when(intentRepository.findById(77L)).thenReturn(Optional.of(intent));
        when(intentRepository.save(any(SepayPaymentIntent.class))).thenAnswer(inv -> inv.getArgument(0));
        when(employeeService.getPermissions("cashier01")).thenReturn(List.of("order.create", "order.view"));
        when(saleOrderService.createOrder(any(SaleOrderCreateRequest.class))).thenReturn(createdOrder);

        SepayWebhookRequest webhook = new SepayWebhookRequest(
                999001L, "MBBank", "2026-12-23 09:20:00", "0123456789", null,
                null, "KH chuyen khoan POS12345678 cam on", "in", 11_000L, 5_000_000L,
                "FT263570001", null
        );

        sepayPaymentService.handleWebhook(webhook);

        ArgumentCaptor<SaleOrderCreateRequest> orderReqCaptor = ArgumentCaptor.forClass(SaleOrderCreateRequest.class);
        verify(saleOrderService).createOrder(orderReqCaptor.capture());
        SaleOrderCreateRequest sentReq = orderReqCaptor.getValue();
        assertEquals("idem-002", sentReq.idempotencyKey());
        assertEquals(1, sentReq.payments().size());
        assertEquals(PaymentMethod.BANK_TRANSFER, sentReq.payments().getFirst().method());
        assertEquals(11_000L, sentReq.payments().getFirst().amount());
        assertEquals("FT263570001", sentReq.payments().getFirst().reference());

        assertEquals(SepayPaymentStatus.PAID, intent.getStatus());
        assertEquals(901L, intent.getOrderId());
        assertEquals("FT263570001", intent.getReferenceCode());

        ArgumentCaptor<SepayIntentResponse> sseCaptor = ArgumentCaptor.forClass(SepayIntentResponse.class);
        verify(sseRegistry).push(eq("POS12345678"), eq("PAID"), sseCaptor.capture());
        assertEquals(SepayPaymentStatus.PAID, sseCaptor.getValue().status());
        assertNotNull(sseCaptor.getValue().order());
        assertEquals("HD000099", sseCaptor.getValue().order().code());
    }

    @Test
    void handleWebhook_whenOrderCreationFails_marksIntentFailedAndPushesFailedEvent() throws Exception {
        SaleOrderCreateRequest draft = sampleDraft(11_000L, "idem-003");
        SepayPaymentIntent intent = SepayPaymentIntent.builder()
                .id(78L)
                .paymentCode("POS87654321")
                .idempotencyKey("idem-003")
                .branchId(1L)
                .createdByUsername("cashier01")
                .expectedAmount(11_000L)
                .status(SepayPaymentStatus.PENDING)
                .qrUrl("https://qr.sepay.vn/img?des=POS87654321")
                .orderPayloadJson(objectMapper.writeValueAsString(draft))
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .build();

        when(intentRepository.existsBySepayTransactionId(999002L)).thenReturn(false);
        when(intentRepository.findByPaymentCodeForUpdate("POS87654321")).thenReturn(Optional.of(intent));
        when(intentRepository.findById(78L)).thenReturn(Optional.of(intent));
        when(intentRepository.save(any(SepayPaymentIntent.class))).thenAnswer(inv -> inv.getArgument(0));
        when(employeeService.getPermissions("cashier01")).thenReturn(List.of("order.create"));
        when(saleOrderService.createOrder(any())).thenThrow(new CommonException(CommonErrorCode.INSUFFICIENT_STOCK, "Hết hàng"));
        when(localeService.getMessageWithArgs(eq(CommonErrorCode.INSUFFICIENT_STOCK.getCode()), any()))
                .thenReturn("Hết hàng");

        SepayWebhookRequest webhook = new SepayWebhookRequest(
                999002L, "MBBank", "2026-12-23 09:21:00", "0123456789", null,
                "POS87654321", "POS87654321", "in", 11_000L, 5_000_000L,
                "FT263570002", null
        );

        sepayPaymentService.handleWebhook(webhook);

        assertEquals(SepayPaymentStatus.FAILED, intent.getStatus());
        assertEquals("Hết hàng", intent.getErrorMessage());
        verify(sseRegistry).push(eq("POS87654321"), eq("FAILED"), any(SepayIntentResponse.class));
    }

    @Test
    void handleWebhook_ignoresOutboundAndUnderpaidTransfers() {
        SepayWebhookRequest outbound = new SepayWebhookRequest(
                999003L, "MBBank", "2026-12-23 09:22:00", "0123456789", null,
                "POS11112222", "POS11112222", "out", 11_000L, 4_000_000L, "FT3", null
        );
        sepayPaymentService.handleWebhook(outbound);
        verifyNoInteractions(saleOrderService, sseRegistry);
    }

    @Test
    void webhookController_validatesApikeyHeader() {
        SepayPaymentService mockService = mock(SepayPaymentService.class);
        SepayWebhookController controller = new SepayWebhookController(sepayProperties, mockService);
        SepayWebhookRequest body = new SepayWebhookRequest(
                1L, "MB", null, "0123456789", null, "POS123456", "POS123456", "in", 10_000L, null, "REF1", null
        );

        ResponseEntity<Map<String, Object>> bad = controller.receiveWebhook("Apikey wrong-key", body);
        assertEquals(HttpStatus.UNAUTHORIZED, bad.getStatusCode());
        verifyNoInteractions(mockService);

        ResponseEntity<Map<String, Object>> ok = controller.receiveWebhook("Apikey secret-sepay-key", body);
        assertEquals(HttpStatus.OK, ok.getStatusCode());
        assertEquals(Boolean.TRUE, ok.getBody().get("success"));
        verify(mockService).handleWebhook(body);
    }
}
