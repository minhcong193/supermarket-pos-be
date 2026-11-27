package minhtc.vn.supermarketposbackend.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.service.AuditDiffService;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.TreeSet;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuditDiffServiceImpl implements AuditDiffService {
    private static final Set<String> IGNORED_FIELDS = Set.of(
            "createdAt",
            "createdBy",
            "updatedAt",
            "updatedBy",
            "version",
            "hibernateLazyInitializer",
            "handler"
    );

    private static final Set<String> SENSITIVE_FIELDS = Set.of(
            "password",
            "passwordHash",
            "otp",
            "accessToken",
            "refreshToken",
            "secret"
    );

    private final ObjectMapper objectMapper;

    /**
     * Tạo snapshot JSON độc lập tại thời điểm gọi.
     */
    public JsonNode snapshot(Object object) {
        if (object == null) {
            return NullNode.instance;
        }

        return objectMapper.valueToTree(object);
    }

    /**
     * So sánh trực tiếp hai object.
     */
    @Override
    public ArrayNode compare(
            Object oldObject,
            Object newObject
    ) {
        JsonNode oldData = snapshot(oldObject);
        JsonNode newData = snapshot(newObject);

        return compare(oldData, newData);
    }

    /**
     * So sánh hai snapshot JsonNode.
     */
    @Override
    public ArrayNode compare(
            JsonNode oldData,
            JsonNode newData
    ) {
        ArrayNode changes = objectMapper.createArrayNode();

        compareNodes(
                "",
                normalizeNull(oldData),
                normalizeNull(newData),
                changes
        );

        return changes;
    }

    /**
     * So sánh đệ quy từng field.
     */
    private void compareNodes(
            String path,
            JsonNode oldNode,
            JsonNode newNode,
            ArrayNode changes
    ) {
        oldNode = normalizeNull(oldNode);
        newNode = normalizeNull(newNode);

        if (oldNode.equals(newNode)) {
            return;
        }

        if (shouldCompareAsObject(oldNode, newNode)) {
            compareObjectNodes(
                    path,
                    oldNode,
                    newNode,
                    changes
            );

            return;
        }

        addChange(
                path,
                oldNode,
                newNode,
                changes
        );
    }

    /**
     * So sánh các field của hai JSON object.
     *
     * TreeSet được dùng để kết quả luôn có thứ tự ổn định.
     */
    private void compareObjectNodes(
            String path,
            JsonNode oldNode,
            JsonNode newNode,
            ArrayNode changes
    ) {
        Set<String> fieldNames = new TreeSet<>();

        if (oldNode.isObject()) {
            oldNode.fieldNames()
                    .forEachRemaining(fieldNames::add);
        }

        if (newNode.isObject()) {
            newNode.fieldNames()
                    .forEachRemaining(fieldNames::add);
        }

        for (String fieldName : fieldNames) {
            if (shouldIgnore(fieldName)) {
                continue;
            }

            String fieldPath = buildPath(
                    path,
                    fieldName
            );

            JsonNode oldValue = getFieldValue(
                    oldNode,
                    fieldName
            );

            JsonNode newValue = getFieldValue(
                    newNode,
                    fieldName
            );

            compareNodes(
                    fieldPath,
                    oldValue,
                    newValue,
                    changes
            );
        }
    }

    /**
     * Thêm một thay đổi vào kết quả.
     */
    private void addChange(
            String path,
            JsonNode oldValue,
            JsonNode newValue,
            ArrayNode changes
    ) {
        ObjectNode change =
                objectMapper.createObjectNode();

        change.put(
                "field",
                path.isBlank() ? "$" : path
        );

        change.set(
                "oldValue",
                normalizeNull(oldValue).deepCopy()
        );

        change.set(
                "newValue",
                normalizeNull(newValue).deepCopy()
        );

        changes.add(change);
    }

    /**
     * Lấy giá trị field. Field không tồn tại được xem là null.
     */
    private JsonNode getFieldValue(
            JsonNode node,
            String fieldName
    ) {
        if (!node.isObject()) {
            return NullNode.instance;
        }

        JsonNode value = node.get(fieldName);

        return normalizeNull(value);
    }

    /**
     * Chuẩn hóa Java null, MissingNode và JSON null.
     */
    private JsonNode normalizeNull(JsonNode node) {
        if (node == null
                || node.isMissingNode()
                || node.isNull()) {
            return NullNode.instance;
        }

        return node;
    }

    /**
     * Cho phép so sánh từng field khi:
     * - Cả hai bên đều là object.
     * - Một bên là object (có chứa field), bên còn lại là null.
     *
     * Đối với object rỗng ({}) và null, trả về false để ghi nhận thay đổi nguyên khối {} <-> null.
     */
    private boolean shouldCompareAsObject(
            JsonNode oldNode,
            JsonNode newNode
    ) {
        boolean oldIsObj = oldNode != null && oldNode.isObject();
        boolean newIsObj = newNode != null && newNode.isObject();

        // Cả hai đều là JSON Object
        if (oldIsObj && newIsObj) {
            return true;
        }

        boolean oldIsNull = oldNode == null || oldNode.isNull();
        boolean newIsNull = newNode == null || newNode.isNull();

        // Nếu một bên là object rỗng {} và bên kia là null -> không bóc tách để addChange ghi nhận
        if ((oldIsObj && oldNode.isEmpty() && newIsNull)
                || (newIsObj && newNode.isEmpty() && oldIsNull)) {
            return false;
        }

        // Một bên là object có dữ liệu, một bên là null (thao tác CREATE hoặc DELETE)
        return (oldIsNull && newIsObj) || (oldIsObj && newIsNull);
    }


    /**
     * Bỏ qua field kỹ thuật hoặc dữ liệu nhạy cảm.
     */
    private boolean shouldIgnore(String fieldName) {
        return IGNORED_FIELDS.contains(fieldName)
                || SENSITIVE_FIELDS.contains(fieldName);
    }

    /**
     * Tạo đường dẫn dạng:
     * group.name
     * address.city
     */
    private String buildPath(
            String parentPath,
            String fieldName
    ) {
        if (parentPath == null || parentPath.isBlank()) {
            return fieldName;
        }

        return parentPath + "." + fieldName;
    }
}
