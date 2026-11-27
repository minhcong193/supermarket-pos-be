package minhtc.vn.supermarketposbackend.dto.request;

import java.awt.*;
import java.util.List;

public record FunctionActionsRequest(
        Long functionId,
        List<Long> actionIds
) {
}
