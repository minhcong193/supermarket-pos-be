package minhtc.vn.supermarketposbackend.dto.response;

import minhtc.vn.supermarketposbackend.enums.BusinessType;

import java.util.List;

public record OnboardingSeedResultResponse(
        BusinessType businessType,
        int createdProductGroupsCount,
        int createdUnitsCount,
        List<String> createdGroupNames,
        List<String> createdUnitNames
) {
}
