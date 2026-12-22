package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.DisposalNoteRequest;
import minhtc.vn.supermarketposbackend.dto.request.ReasonRequest;
import minhtc.vn.supermarketposbackend.dto.response.DisposalNoteResponse;

import java.util.List;

public interface DisposalNoteService {

    DisposalNoteResponse create(DisposalNoteRequest request);

    DisposalNoteResponse updateDraft(Long id, DisposalNoteRequest request);

    void deleteDraft(Long id);

    DisposalNoteResponse submitForApproval(Long id);

    DisposalNoteResponse approve(Long id);

    DisposalNoteResponse reject(Long id, ReasonRequest request);

    DisposalNoteResponse findById(Long id);

    List<DisposalNoteResponse> findAllInScope();
}