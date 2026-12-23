package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.SaleOrderCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.SepayWebhookRequest;
import minhtc.vn.supermarketposbackend.dto.response.SepayIntentResponse;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface SepayPaymentService {

    SepayIntentResponse createIntent(SaleOrderCreateRequest request);

    SepayIntentResponse getIntentStatus(String paymentCode);

    SepayIntentResponse cancelIntent(String paymentCode);

    SseEmitter subscribeStream(String paymentCode);

    void handleWebhook(SepayWebhookRequest payload);
}
