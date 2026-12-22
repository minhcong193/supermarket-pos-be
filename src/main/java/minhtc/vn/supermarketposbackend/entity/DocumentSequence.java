package minhtc.vn.supermarketposbackend.entity;

import jakarta.persistence.*;
import lombok.*;
import minhtc.vn.supermarketposbackend.enums.DocumentType;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "document_sequence",
        uniqueConstraints = @UniqueConstraint(name = "uq_document_sequence_branch_type", columnNames = {"branch_id", "doc_type"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentSequence {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "document_sequence_seq")
    @SequenceGenerator(name = "document_sequence_seq", sequenceName = "document_sequence_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Enumerated(EnumType.STRING)
    @Column(name = "doc_type", nullable = false, length = 10)
    private DocumentType docType;

    @Column(name = "last_number", nullable = false)
    @Builder.Default
    private Long lastNumber = 0L;

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
}