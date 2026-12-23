package minhtc.vn.supermarketposbackend.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.config.SepayProperties;
import minhtc.vn.supermarketposbackend.dto.request.SaleOrderCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.SepayWebhookRequest;
import minhtc.vn.supermarketposbackend.dto.response.SaleOrderResponse;
import minhtc.vn.supermarketposbackend.dto.response.SepayIntentResponse;
import minhtc.vn.supermarketposbackend.entity.Branch;
import minhtc.vn.supermarketposbackend.entity.SepayPaymentIntent;
import minhtc.vn.supermarketposbackend.entity.WorkShift;
import minhtc.vn.supermarketposbackend.enums.PaymentMethod;
import minhtc.vn.supermarketposbackend.enums.SepayPaymentStatus;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.SepayPaymentIntentRepository;
import minhtc.vn.supermarketposbackend.service.*;
import minhtc.vn.supermarketposbackend.util.OrderPricingEngine;
import minhtc.vn.supermarketposbackend.util.SecurityContextUtils;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Slf4j
public class SepayPaymentServiceImpl implements SepayPaymentService {

    private final SepayProperties sepayProperties;
    private final SepayPaymentIntentRepository intentRepository;
    private final SepaySseRegistry sseRegistry;
    private final SaleOrderService saleOrderService;
    private final BranchAccessService branchAccessService;
    private final WorkShiftService workShiftService;
    private final EmployeeService employeeService;
    private final LocaleService localeService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate requiresNewTx;

    public SepayPaymentServiceImpl(
            SepayProperties sepayProperties,
            SepayPaymentIntentRepository intentRepository,
            SepaySseRegistry sseRegistry,
            SaleOrderService saleOrderService,
            BranchAccessService branchAccessService,
            WorkShiftService workShiftService,
            EmployeeService employeeService,
            LocaleService localeService,
            ObjectMapper objectMapper,
            PlatformTransactionManager transactionManager
    ) {
        this.sepayProperties = sepayProperties;
        this.intentRepository = intentRepository;
        this.sseRegistry = sseRegistry;
        this.saleOrderService = saleOrderService;
        this.branchAccessService = branchAccessService;
        this.workShiftService = workShiftService;
        this.employeeService = employeeService;
        this.localeService = localeService;
        this.objectMapper = objectMapper;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    @Transactional
    public SepayIntentResponse createIntent(SaleOrderCreateRequest request) {
        if (!sepayProperties.isQrConfigured()) {
            throw new CommonException(CommonErrorCode.SEPAY_NOT_CONFIGURED);
        }

        Branch branch = branchAccessService.resolveAndVerifyBranchForRequest(request.branchId());
        WorkShift shift = workShiftService.requireOpenShift(branch.getId(), false);
        String username = branchAccessService.getCurrentUsername();

        String idempotencyKey = (request.idempotencyKey() != null && !request.idempotencyKey().isBlank())
                ? request.idempotencyKey().trim()
                : UUID.randomUUID().toString();

        // Kiểm tra idempotencyKey trước để không sinh thừa QR cho cùng 1 lượt thanh toán
        Optional<SepayPaymentIntent> existingOpt = intentRepository.findByIdempotencyKey(idempotencyKey);
        if (existingOpt.isPresent()) {
            SepayPaymentIntent existing = existingOpt.get();
            branchAccessService.assertRecordBranchAccessibleOrNotFound(existing.getBranchId());
            if (existing.getStatus() == SepayPaymentStatus.PAID) {
                return toResponse(existing, loadOrderSafely(existing.getOrderId()));
            }
            if (existing.getStatus() == SepayPaymentStatus.PROCESSING) {
                return toResponse(existing, null);
            }
            if (existing.getStatus() == SepayPaymentStatus.PENDING
                    && LocalDateTime.now().isBefore(existing.getExpiresAt())) {
                return toResponse(existing, null);
            }
        }

        // Tính lại tổng đơn từ server và kiểm tra chênh lệch giá
        OrderPricingEngine.OrderCalculation calc = saleOrderService.previewPricing(request);
        long expectedAmount = calc.totalPayable();
        if (request.clientExpectedTotal() != null && !request.clientExpectedTotal().equals(expectedAmount)) {
            throw CommonException.withDetails(
                    CommonErrorCode.PRICE_MISMATCH,
                    Map.of("server_total", expectedAmount)
            );
        }

        // Chuẩn hóa bản nháp đơn hàng (gắn branchId thực tế + idempotencyKey)
        SaleOrderCreateRequest normalizedDraft = new SaleOrderCreateRequest(
                branch.getId(),
                request.customerId(),
                request.items(),
                request.orderDiscountType(),
                request.orderDiscountValue(),
                expectedAmount,
                List.of(),
                idempotencyKey,
                request.offlineSoldAt(),
                request.note()
        );

        String paymentCode = generateUniquePaymentCode();
        String qrUrl = buildQrUrl(expectedAmount, paymentCode);
        String payloadJson = serializeJson(normalizedDraft);
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(Math.max(1, sepayProperties.getIntentTtlMinutes()));

        SepayPaymentIntent intent = existingOpt.orElseGet(SepayPaymentIntent::new);
        intent.setPaymentCode(paymentCode);
        intent.setIdempotencyKey(idempotencyKey);
        intent.setBranchId(branch.getId());
        intent.setShiftId(shift != null ? shift.getId() : null);
        intent.setCreatedByUsername(username);
        intent.setExpectedAmount(expectedAmount);
        intent.setAmountIn(null);
        intent.setStatus(SepayPaymentStatus.PENDING);
        intent.setQrUrl(qrUrl);
        intent.setOrderPayloadJson(payloadJson);
        intent.setSepayTransactionId(null);
        intent.setReferenceCode(null);
        intent.setOrderId(null);
        intent.setErrorMessage(null);
        intent.setExpiresAt(expiresAt);
        intent.setPaidAt(null);

        SepayPaymentIntent saved = intentRepository.save(intent);
        return toResponse(saved, null);
    }

    @Override
    @Transactional
    public SepayIntentResponse getIntentStatus(String paymentCode) {
        SepayPaymentIntent intent = intentRepository.findByPaymentCodeIgnoreCase(paymentCode.trim())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(intent.getBranchId());

        if (intent.getStatus() == SepayPaymentStatus.PENDING
                && LocalDateTime.now().isAfter(intent.getExpiresAt())) {
            intent.setStatus(SepayPaymentStatus.EXPIRED);
            intentRepository.save(intent);
        }

        SaleOrderResponse order = intent.getOrderId() != null ? loadOrderSafely(intent.getOrderId()) : null;
        return toResponse(intent, order);
    }

    @Override
    @Transactional
    public SepayIntentResponse cancelIntent(String paymentCode) {
        SepayPaymentIntent intent = intentRepository.findByPaymentCodeIgnoreCase(paymentCode.trim())
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_FOUND));
        branchAccessService.assertRecordBranchAccessibleOrNotFound(intent.getBranchId());

        if (intent.getStatus() == SepayPaymentStatus.PENDING) {
            intent.setStatus(SepayPaymentStatus.CANCELLED);
            intentRepository.save(intent);
            sseRegistry.closeAll(intent.getPaymentCode());
        }

        SaleOrderResponse order = intent.getOrderId() != null ? loadOrderSafely(intent.getOrderId()) : null;
        return toResponse(intent, order);
    }

    @Override
    @Transactional
    public SseEmitter subscribeStream(String paymentCode) {
        SepayIntentResponse current = getIntentStatus(paymentCode);
        long timeoutMs = (Math.max(1, sepayProperties.getIntentTtlMinutes()) + 1L) * 60_000L;
        SseEmitter emitter = sseRegistry.register(current.paymentCode(), timeoutMs);

        if (current.status() == SepayPaymentStatus.PAID
                || current.status() == SepayPaymentStatus.FAILED
                || current.status() == SepayPaymentStatus.EXPIRED
                || current.status() == SepayPaymentStatus.CANCELLED) {
            sseRegistry.push(current.paymentCode(), current.status().name(), current);
        }
        return emitter;
    }

    /**
     * Phương án B: Xử lý SePay Webhook -> Tách thành 3 transaction ngắn (REQUIRES_NEW)
     * 1) Claim phiên thanh toán (PENDING/EXPIRED -> PROCESSING) có lock FOR UPDATE.
     * 2) Chốt SaleOrder & trừ kho dưới danh tính thu ngân tạo QR (dùng chung idempotencyKey).
     * 3) Cập nhật trạng thái PAID/FAILED và bắn SSE real-time sang FE sau khi DB đã commit.
     */
    @Override
    public void handleWebhook(SepayWebhookRequest payload) {
        if (payload == null || !"in".equalsIgnoreCase(payload.transferType())) {
            return;
        }
        if (payload.id() != null && intentRepository.existsBySepayTransactionId(payload.id())) {
            log.info("Bỏ qua webhook SePay trùng lặp transactionId={}", payload.id());
            return;
        }

        String matchedCode = extractPaymentCode(payload.code(), payload.content(), payload.description());
        if (matchedCode == null) {
            log.info("Webhook SePay không chứa mã thanh toán POS (content={})", payload.content());
            return;
        }

        String referenceCode = (payload.referenceCode() != null && !payload.referenceCode().isBlank())
                ? payload.referenceCode().trim()
                : (payload.id() != null ? "SEPAY-" + payload.id() : matchedCode);

        // TX 1: Khóa & đánh dấu PROCESSING để chống 2 webhook xử lý song song
        SepayPaymentIntent claimed = requiresNewTx.execute(status -> {
            SepayPaymentIntent intent = intentRepository.findByPaymentCodeForUpdate(matchedCode).orElse(null);
            if (intent == null) {
                log.warn("Không tìm thấy SepayPaymentIntent cho mã {}", matchedCode);
                return null;
            }
            if (intent.getStatus() == SepayPaymentStatus.PAID
                    || intent.getStatus() == SepayPaymentStatus.PROCESSING) {
                log.info("Phiên {} đã ở trạng thái {}, bỏ qua webhook", matchedCode, intent.getStatus());
                return null;
            }
            if (payload.id() != null && intentRepository.existsBySepayTransactionId(payload.id())) {
                return null;
            }
            if (payload.transferAmount() == null || payload.transferAmount() < intent.getExpectedAmount()) {
                log.warn("Số tiền chuyển ({}) nhỏ hơn số tiền cần thu ({}) cho mã {}",
                        payload.transferAmount(), intent.getExpectedAmount(), matchedCode);
                return null;
            }

            intent.setStatus(SepayPaymentStatus.PROCESSING);
            intent.setSepayTransactionId(payload.id());
            intent.setAmountIn(payload.transferAmount());
            intent.setReferenceCode(referenceCode);
            intent.setPaidAt(LocalDateTime.now());
            return intentRepository.save(intent);
        });

        if (claimed == null) {
            return;
        }

        // TX 2: Chốt đơn hàng tự động trong transaction độc lập (impersonate thu ngân tạo QR)
        SaleOrderResponse completedOrder = null;
        String failureMessage = null;
        try {
            completedOrder = createOrderForIntent(claimed, referenceCode);
        } catch (Exception ex) {
            log.error("SePay đã nhận tiền (code={}, ref={}) nhưng chốt đơn thất bại",
                    claimed.getPaymentCode(), referenceCode, ex);
            failureMessage = resolveErrorMessage(ex);
        }

        // TX 3: Ghi kết quả PAID / FAILED vào DB rồi bắn SSE sang FE
        final SaleOrderResponse finalOrder = completedOrder;
        final String finalError = failureMessage;
        SepayIntentResponse eventPayload = requiresNewTx.execute(status -> {
            SepayPaymentIntent intent = intentRepository.findById(claimed.getId()).orElseThrow();
            if (finalOrder != null) {
                intent.setStatus(SepayPaymentStatus.PAID);
                intent.setOrderId(finalOrder.id());
                intent.setErrorMessage(null);
            } else {
                intent.setStatus(SepayPaymentStatus.FAILED);
                intent.setErrorMessage(finalError);
            }
            SepayPaymentIntent updated = intentRepository.save(intent);
            return toResponse(updated, finalOrder);
        });

        if (eventPayload != null) {
            sseRegistry.push(eventPayload.paymentCode(), eventPayload.status().name(), eventPayload);
        }
    }

    private SaleOrderResponse createOrderForIntent(SepayPaymentIntent intent, String referenceCode) throws Exception {
        SaleOrderCreateRequest draft = objectMapper.readValue(
                intent.getOrderPayloadJson(), SaleOrderCreateRequest.class
        );
        SaleOrderCreateRequest finalizedReq = new SaleOrderCreateRequest(
                intent.getBranchId(),
                draft.customerId(),
                draft.items(),
                draft.orderDiscountType(),
                draft.orderDiscountValue(),
                intent.getExpectedAmount(),
                List.of(new SaleOrderCreateRequest.PaymentRequest(
                        PaymentMethod.BANK_TRANSFER,
                        intent.getExpectedAmount(),
                        referenceCode
                )),
                intent.getIdempotencyKey(),
                draft.offlineSoldAt(),
                draft.note()
        );

        Authentication previousAuth = SecurityContextUtils.getAuthentication();
        try {
            List<SimpleGrantedAuthority> authorities = employeeService
                    .getPermissions(intent.getCreatedByUsername())
                    .stream()
                    .map(SimpleGrantedAuthority::new)
                    .toList();
            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                    intent.getCreatedByUsername(), null, authorities
            );
            SecurityContextUtils.setAuthentication(auth);

            return requiresNewTx.execute(status -> saleOrderService.createOrder(finalizedReq));
        } finally {
            if (previousAuth != null) {
                SecurityContextUtils.setAuthentication(previousAuth);
            } else {
                SecurityContextHolder.clearContext();
            }
        }
    }

    private String resolveErrorMessage(Exception ex) {
        if (ex instanceof CommonException ce) {
            try {
                return localeService.getMessageWithArgs(ce.getErrorCode().getCode(), ce.getMessageArgs());
            } catch (Exception ignored) {
                return ce.getErrorCode().name();
            }
        }
        return ex.getMessage() != null ? ex.getMessage() : "Không thể tự động chốt đơn hàng.";
    }

    private SaleOrderResponse loadOrderSafely(Long orderId) {
        if (orderId == null) {
            return null;
        }
        try {
            return saleOrderService.findById(orderId);
        } catch (Exception ex) {
            log.warn("Không thể tải chi tiết đơn hàng id={}: {}", orderId, ex.getMessage());
            return null;
        }
    }

    String extractPaymentCode(String... candidates) {
        String prefix = sepayProperties.normalizedPrefix();
        // Ưu tiên khớp đúng định dạng chuẩn <PREFIX> + 8 chữ số (không nuốt chữ cái phía sau)
        Pattern digitCodePattern = Pattern.compile("(?<![A-Z0-9])" + Pattern.quote(prefix) + "\\d{8}(?!\\d)");
        // Dự phòng cho mã chữ-số phân tách bằng dấu cách / dấu chấm / dấu gạch
        Pattern delimitedPattern = Pattern.compile("(?<![A-Z0-9])" + Pattern.quote(prefix) + "[A-Z0-9]{6,12}(?![A-Z0-9])");

        for (String candidate : candidates) {
            if (candidate == null || candidate.isBlank()) {
                continue;
            }
            String upper = candidate.toUpperCase();
            Matcher m1 = digitCodePattern.matcher(upper);
            if (m1.find()) {
                return m1.group();
            }
            Matcher m2 = delimitedPattern.matcher(upper);
            if (m2.find()) {
                return m2.group();
            }
        }
        return null;
    }

    private String generateUniquePaymentCode() {
        String prefix = sepayProperties.normalizedPrefix();
        for (int attempt = 0; attempt < 10; attempt++) {
            String ts = String.valueOf(System.currentTimeMillis());
            String tail = ts.length() > 5 ? ts.substring(ts.length() - 5) : String.format("%05d", Long.parseLong(ts));
            int rand = ThreadLocalRandom.current().nextInt(100, 1000);
            String code = prefix + tail + rand;
            if (!intentRepository.existsByPaymentCodeIgnoreCase(code)) {
                return code;
            }
        }
        return prefix + String.format("%08d", ThreadLocalRandom.current().nextInt(10_000_000, 100_000_000));
    }

    private String buildQrUrl(long amount, String paymentCode) {
        return UriComponentsBuilder.fromUriString("https://qr.sepay.vn/img")
                .queryParam("acc", sepayProperties.getAccountNumber().trim())
                .queryParam("bank", sepayProperties.getBankCode().trim())
                .queryParam("amount", amount)
                .queryParam("des", paymentCode)
                .queryParam("template", sepayProperties.getQrTemplate())
                .build()
                .encode()
                .toUriString();
    }

    private String serializeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new CommonException(CommonErrorCode.INTERNAL_SERVER_ERROR);
        }
    }

    private SepayIntentResponse toResponse(SepayPaymentIntent intent, SaleOrderResponse order) {
        return new SepayIntentResponse(
                intent.getPaymentCode(),
                intent.getStatus(),
                intent.getExpectedAmount(),
                intent.getAmountIn(),
                sepayProperties.getBankCode(),
                sepayProperties.getAccountNumber(),
                sepayProperties.getAccountName(),
                intent.getQrUrl(),
                intent.getExpiresAt(),
                intent.getReferenceCode(),
                intent.getPaidAt(),
                intent.getOrderId(),
                order,
                intent.getErrorMessage()
        );
    }
}
