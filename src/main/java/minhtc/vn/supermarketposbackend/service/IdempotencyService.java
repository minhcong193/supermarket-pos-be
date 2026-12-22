package minhtc.vn.supermarketposbackend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.entity.IdempotencyRecord;
import minhtc.vn.supermarketposbackend.repository.IdempotencyRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * R-GD-03: Chống tạo trùng trong 24 giờ cho các request tạo chứng từ mang idempotency_key.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class IdempotencyService {

    private static final long TTL_HOURS = 24L;

    private final IdempotencyRecordRepository idempotencyRecordRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public <T> T execute(String idempotencyKey, String endpoint, Class<T> responseType, Supplier<T> action) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return action.get();
        }

        String trimmedKey = idempotencyKey.trim();
        LocalDateTime now = LocalDateTime.now();

        Optional<IdempotencyRecord> existingOpt = idempotencyRecordRepository
                .findByIdempotencyKeyAndEndpoint(trimmedKey, endpoint);

        if (existingOpt.isPresent()) {
            IdempotencyRecord existing = existingOpt.get();
            if (existing.getExpiresAt().isAfter(now)) {
                try {
                    return objectMapper.readValue(existing.getResponseBody(), responseType);
                } catch (Exception e) {
                    log.warn("Failed to deserialize cached idempotency response for key {}", trimmedKey, e);
                }
            } else {
                idempotencyRecordRepository.delete(existing);
            }
        }

        T result = action.get();

        try {
            String json = objectMapper.writeValueAsString(result);
            idempotencyRecordRepository.save(IdempotencyRecord.builder()
                    .idempotencyKey(trimmedKey)
                    .endpoint(endpoint)
                    .responseBody(json)
                    .createdAt(now)
                    .expiresAt(now.plusHours(TTL_HOURS))
                    .build());
        } catch (Exception e) {
            log.error("Failed to store idempotency record for key {}", trimmedKey, e);
            throw new IllegalStateException("Could not persist idempotency record", e);
        }

        return result;
    }
}