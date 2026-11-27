package minhtc.vn.supermarketposbackend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;

public interface AuditDiffService {
    ArrayNode compare(
            Object oldObject,
            Object newObject
    );

    ArrayNode compare(
            JsonNode oldData,
            JsonNode newData
    );
}
