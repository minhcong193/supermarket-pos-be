package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.dto.request.SaleOrderCreateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.dto.response.SepayIntentResponse;
import minhtc.vn.supermarketposbackend.service.SepayPaymentService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1/payments/sepay")
@RequiredArgsConstructor
public class SepayPaymentController extends BaseController {

    private final SepayPaymentService sepayPaymentService;

    @PostMapping("/intents")
    @PreAuthorize("hasAuthority('order.create')")
    public ResponseEntity<BaseResponse<SepayIntentResponse>> createIntent(
            @Valid @RequestBody SaleOrderCreateRequest request) {
        return success(sepayPaymentService.createIntent(request));
    }

    @GetMapping("/intents/{paymentCode}")
    @PreAuthorize("hasAnyAuthority('order.create', 'order.view')")
    public ResponseEntity<BaseResponse<SepayIntentResponse>> getIntentStatus(
            @PathVariable String paymentCode) {
        return success(sepayPaymentService.getIntentStatus(paymentCode));
    }

    @PostMapping("/intents/{paymentCode}/cancel")
    @PreAuthorize("hasAuthority('order.create')")
    public ResponseEntity<BaseResponse<SepayIntentResponse>> cancelIntent(
            @PathVariable String paymentCode) {
        return success(sepayPaymentService.cancelIntent(paymentCode));
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @PreAuthorize("hasAnyAuthority('order.create', 'order.view')")
    public SseEmitter stream(@RequestParam("code") String paymentCode) {
        return sepayPaymentService.subscribeStream(paymentCode);
    }
}
