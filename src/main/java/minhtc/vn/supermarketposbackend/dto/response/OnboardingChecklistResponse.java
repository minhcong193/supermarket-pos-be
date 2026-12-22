package minhtc.vn.supermarketposbackend.dto.response;

import java.util.List;

public record OnboardingChecklistResponse(
        Integer setupStep,
        Boolean setupCompleted,
        Boolean setupSkipped,
        boolean hasProducts,
        boolean hasInitialStock,
        boolean hasInvitedStaff,
        boolean hasFirstOrder,
        List<ChecklistItem> items
) {
    public record ChecklistItem(
            String key,
            String title,
            boolean completed,
            String actionLink
    ) {
    }
}
