package minhtc.vn.supermarketposbackend.aspect;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.entity.AuditLog;
import minhtc.vn.supermarketposbackend.entity.BaseAuditEntity;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.repository.AuditLogRepository;
import minhtc.vn.supermarketposbackend.service.AuditDiffService;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.expression.MethodBasedEvaluationContext;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.core.annotation.Order;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

@Aspect
@Component
@RequiredArgsConstructor
@Order(1)
@Slf4j
public class AuditAspect {
    private final EntityManager entityManager;
    private final ObjectMapper objectMapper;
    private final AuditLogRepository auditLogRepository;
    private final AuditDiffService auditDiffService;

    private final ExpressionParser parser = new SpelExpressionParser();

    private final ParameterNameDiscoverer parameterNameDiscoverer =
            new DefaultParameterNameDiscoverer();

    @Around("@annotation(audited)")
    public Object audit(ProceedingJoinPoint joinPoint, Audited audited) throws Throwable {
        // 1. Kiểm tra aspect có đang thuộc 1 transaction không

        // 2. lấy method của class service impl
        Method method = getTargetMethod(joinPoint);

        // 3. lấy context đã đóng gói thông tin sử dùng được cho SpEL
        EvaluationContext evaluationContext = createEvaluationContext(
                joinPoint, method
        );

        // 4. Lấy ObjectId: lấy id nếu trường hợp delete hoặc update từ annotation Audited
        Object objectId = evaluateExpression(audited.id(), evaluationContext);

        // 5. lưu lại Old data khi delete và update
        JsonNode oldData = null;
        if (AuditAction.DELETE.equals(audited.action()) ||
                AuditAction.UPDATE.equals(audited.action()))
            oldData = loadData(audited.entityClass(), objectId);

        // 6. thực thi logic chính
        // 6.1 thực thi
        Object result = joinPoint.proceed();

        // 6.2 gán result vào context
        evaluationContext.setVariable("result", result);

        // 6.3 lấy ra id khi create
        if (AuditAction.CREATE.equals(audited.action()))
            objectId = evaluateExpression(audited.resultId(), evaluationContext);

        // 7 Đẩy dữ liệu xuống db
        entityManager.flush();

        // 8. lấy ra dữ liệu mới khi create và update
        JsonNode newData = null;
        if (AuditAction.CREATE.equals(audited.action())
            || AuditAction.UPDATE.equals(audited.action()))
            newData = loadData(audited.entityClass(), objectId);

        // 9. Só sánh oldData va newData
        JsonNode changes = auditDiffService.compare(oldData, newData);

        // 10. Kiểm tra xem nếu Update mà không có gì thay đổi thì không lưu audit
        if (AuditAction.UPDATE.equals(audited.action()) && changes.isEmpty())
            return result;

        // 11. lấy reason nếu có
        String reason = null;
        if (!StringUtils.isBlank(audited.reason()))
            reason = evaluateStringExpression(audited.reason(), evaluationContext);

        // 12. lưu Auditlog
        auditLogRepository.save(AuditLog.builder()
                        .action(audited.action())
                        .changes(changes)
                        .entityId(String.valueOf(objectId))
                        .entityType(audited.entityClass().getSimpleName())
                        .newData(newData)
                        .oldData(oldData)
                        .reason(reason)
                .build());

        // 13.trả về result
        return result;
    }

    private JsonNode loadData(Class<? extends BaseAuditEntity> entityClass, Object objectId) {
        Object savedData = entityManager.find(entityClass, objectId);
        if (savedData == null)
            return null;

        return sanitize(objectMapper.valueToTree(savedData));
    }

    /**
     * làm sạch dữ liệu: mask giữ liệu secret và số điện thoại, chuẩn hóa giá trị null
     * @param jsonNode
     * @return
     */
    private JsonNode sanitize(JsonNode jsonNode) {
        if (jsonNode == null || jsonNode.isNull())
            return NullNode.instance;

        if (jsonNode.isArray()) {
            ArrayNode sanitizedArray = objectMapper.createArrayNode();
            for (JsonNode item: jsonNode) {
                sanitizedArray.add(sanitize(item));
            }

            return sanitizedArray;
        }

        if (!jsonNode.isObject())
            return jsonNode.deepCopy();

        ObjectNode sanitizedNode = objectMapper.createObjectNode();
        Iterator<String> fieldNames = jsonNode.fieldNames();
        while(fieldNames.hasNext()) {
            String fieldName = fieldNames.next();
            JsonNode value = jsonNode.get(fieldName);

            if (isSecretFieldName(fieldName)) {
                sanitizedNode.put(fieldName, "***");
                continue;
            }
            if (isPhoneNumberFieldName(fieldName)) {
                sanitizedNode.put(fieldName, value == null || value.isNull() ? null : maskPhone(value.asText()));
                continue;
            }
            sanitizedNode.put(fieldName, sanitize(value));
        }
        return sanitizedNode;
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return "***";
        }

        return phone.substring(0, 3)
                + "****"
                + phone.substring(phone.length() - 3);
    }

    private boolean isSecretFieldName(String fieldName) {
        String normalized = fieldName.toLowerCase(Locale.ROOT);

        return normalized.contains("password")
                || normalized.contains("token")
                || normalized.contains("otp")
                || normalized.contains("secret");
    }

    private boolean isPhoneNumberFieldName(String fieldName) {
        String normalized = fieldName.toLowerCase(Locale.ROOT);

        return normalized.equals("phone")
                || normalized.equals("phonenumber")
                || normalized.equals("mobile")
                || normalized.equals("mobilenumber");
    }

    /*
     * Tìm hàm triển khai thực sự nếu method được lấy ra của interface của service
     * @param joinPoint
     * @return
     */
    private Method getTargetMethod(
            ProceedingJoinPoint joinPoint
    ) {
        MethodSignature signature =
                (MethodSignature) joinPoint.getSignature();

        Method interfaceMethod = signature.getMethod();

        Class<?> targetClass =
                joinPoint.getTarget().getClass();

        return AopUtils.getMostSpecificMethod(
                interfaceMethod,
                targetClass
        );
    }

    /**
     * Phương thức chứa context để sử dụng cho SpEL
     * @param joinPoint
     * @param method
     * @return
     */
    private EvaluationContext createEvaluationContext(
            ProceedingJoinPoint joinPoint,
            Method method
    ) {
        return new MethodBasedEvaluationContext(
                joinPoint.getTarget(),
                method,
                joinPoint.getArgs(),
                parameterNameDiscoverer
        );
    }

    private Object evaluateExpression(String expression, EvaluationContext context) {
        if (StringUtils.isBlank(expression))
            return null;
        return parser.parseExpression(expression)
                .getValue(context);
    }

    private String evaluateStringExpression(String expression, EvaluationContext context) {
        Object value = evaluateExpression(expression, context);

        return value == null ? null : String.valueOf(value);
    }
}
