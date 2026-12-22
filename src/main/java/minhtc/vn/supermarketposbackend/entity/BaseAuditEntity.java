package minhtc.vn.supermarketposbackend.entity;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
public abstract class BaseAuditEntity {

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "TIMESTAMP")
    protected LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false, columnDefinition = "TIMESTAMP")
    private LocalDateTime updatedAt;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private String createdBy;

    @LastModifiedBy
    @Column(name = "updated_by")
    private String updatedBy;

    public List<JsonNode> compareFields(Object newObject) throws IllegalAccessException {
        List<JsonNode> list = new ArrayList<>();
        Field[] fields = this.getClass().getDeclaredFields();
        ObjectMapper objectMapper = new ObjectMapper();
        for (Field field: fields) {
            field.setAccessible(true);
            var thisValue = field.get(this);
            var newValue = field.get(newObject);
            if (thisValue != null && !thisValue.equals(newValue) ||
                    thisValue == null && newValue != null) {
                ObjectNode objectNode = objectMapper.createObjectNode();
                objectNode.put("fieldName", field.getName());
                objectNode.put("old", thisValue != null ? thisValue.toString() : null);
                objectNode.put("new", newValue != null ? newValue.toString() : null);
                objectNode.put("type", field.getType().getSimpleName());
                list.add(objectNode);
            }
        }
        return list;
    }
}
