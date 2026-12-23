package minhtc.vn.supermarketposbackend.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
@RequiredArgsConstructor
@Slf4j
public class SepaySseRegistry {

    private final ObjectMapper objectMapper;
    private final Map<String, CopyOnWriteArrayList<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter register(String paymentCode, long timeoutMs) {
        String key = normalizeKey(paymentCode);
        SseEmitter emitter = new SseEmitter(timeoutMs);
        emitters.computeIfAbsent(key, k -> new CopyOnWriteArrayList<>()).add(emitter);

        Runnable cleanup = () -> remove(key, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(ex -> cleanup.run());

        try {
            String json = objectMapper.writeValueAsString(
                    Map.of("paymentCode", paymentCode, "status", "CONNECTED")
            );
            emitter.send(SseEmitter.event()
                    .name("CONNECTED")
                    .data(json, MediaType.APPLICATION_JSON));
        } catch (IOException e) {
            cleanup.run();
        }
        return emitter;
    }

    public void push(String paymentCode, String eventName, Object payload) {
        String key = normalizeKey(paymentCode);
        List<SseEmitter> list = emitters.get(key);
        if (list == null || list.isEmpty()) {
            return;
        }

        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            log.error("Không thể serialize SSE payload cho paymentCode={}", paymentCode, e);
            return;
        }

        boolean terminal = "PAID".equalsIgnoreCase(eventName)
                || "FAILED".equalsIgnoreCase(eventName)
                || "EXPIRED".equalsIgnoreCase(eventName)
                || "CANCELLED".equalsIgnoreCase(eventName);

        for (SseEmitter emitter : list) {
            try {
                emitter.send(SseEmitter.event()
                        .name(eventName)
                        .data(json, MediaType.APPLICATION_JSON));
                if (terminal) {
                    emitter.complete();
                    remove(key, emitter);
                }
            } catch (IOException e) {
                remove(key, emitter);
            }
        }
    }

    public void closeAll(String paymentCode) {
        String key = normalizeKey(paymentCode);
        List<SseEmitter> list = emitters.remove(key);
        if (list == null) {
            return;
        }
        for (SseEmitter emitter : list) {
            try {
                emitter.complete();
            } catch (Exception ignored) {
                // ignore
            }
        }
    }

    @Scheduled(fixedRate = 20_000)
    public void sendHeartbeats() {
        emitters.forEach((key, list) -> {
            for (SseEmitter emitter : list) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));
                } catch (IOException e) {
                    remove(key, emitter);
                }
            }
        });
    }

    private void remove(String key, SseEmitter emitter) {
        List<SseEmitter> list = emitters.get(key);
        if (list != null) {
            list.remove(emitter);
            if (list.isEmpty()) {
                emitters.remove(key);
            }
        }
    }

    private String normalizeKey(String paymentCode) {
        return paymentCode == null ? "" : paymentCode.trim().toUpperCase();
    }
}
