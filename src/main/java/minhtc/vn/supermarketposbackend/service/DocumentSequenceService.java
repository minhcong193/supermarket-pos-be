package minhtc.vn.supermarketposbackend.service;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.entity.DocumentSequence;
import minhtc.vn.supermarketposbackend.enums.DocumentType;
import minhtc.vn.supermarketposbackend.repository.DocumentSequenceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * R-GD-06: Cấp mã chứng từ tăng dần theo chi nhánh: HD000001, TH000001, PN000001, KK000001, XH000001.
 */
@Service
@RequiredArgsConstructor
public class DocumentSequenceService {

    private final DocumentSequenceRepository documentSequenceRepository;

    @Transactional
    public String nextCode(Long branchId, DocumentType type) {
        DocumentSequence seq = documentSequenceRepository.findForUpdate(branchId, type)
                .orElseGet(() -> documentSequenceRepository.save(DocumentSequence.builder()
                        .branchId(branchId)
                        .docType(type)
                        .lastNumber(0L)
                        .updatedAt(LocalDateTime.now())
                        .build()));

        long next = seq.getLastNumber() + 1L;
        seq.setLastNumber(next);
        seq.setUpdatedAt(LocalDateTime.now());
        documentSequenceRepository.save(seq);

        return "%s%06d".formatted(type.getPrefix(), next);
    }
}