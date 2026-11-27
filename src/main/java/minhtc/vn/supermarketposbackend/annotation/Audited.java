package minhtc.vn.supermarketposbackend.annotation;

import minhtc.vn.supermarketposbackend.entity.BaseAuditEntity;
import minhtc.vn.supermarketposbackend.enums.AuditAction;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audited {
    AuditAction action();
    Class<? extends BaseAuditEntity> entityClass();
    // SpEL lấy ID từ tham số, ví dụ "#id" hoặc "#dto.id"
    String id() default "";
    // SpEL lấy ID từ kết quả create
    String resultId() default "#result.id";
    // List SpEL lấy id từ kết quả create batch
    String resultIds() default "";
    // SpEL lấy reason của thao tác
    String reason() default "";

}
