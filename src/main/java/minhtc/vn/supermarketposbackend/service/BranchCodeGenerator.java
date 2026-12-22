package minhtc.vn.supermarketposbackend.service;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.repository.BranchRepository;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BranchCodeGenerator {

    private static final String FORMAT_BRANCH_CODE = "CN%02d";

    private final BranchRepository branchRepository;

    public String generate() {
        Long seq = branchRepository.nextBranchCodeSequence();
        return FORMAT_BRANCH_CODE.formatted(seq);
    }
}
