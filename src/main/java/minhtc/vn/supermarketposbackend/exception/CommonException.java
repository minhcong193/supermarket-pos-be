package minhtc.vn.supermarketposbackend.exception;

import lombok.Getter;

@Getter
public class CommonException extends RuntimeException {
    private final CommonErrorCode errorCode;
    private final Object[] messageArgs;
    private final Object details;

    public CommonException(CommonErrorCode errorCode, Object... args) {
        this.errorCode = errorCode;
        this.messageArgs = args;
        this.details = null;
    }

    public static CommonException withDetails(CommonErrorCode errorCode, Object details, Object... args) {
        return new CommonException(errorCode, details, args);
    }

    private CommonException(CommonErrorCode errorCode, Object details, Object[] messageArgs) {
        this.errorCode = errorCode;
        this.details = details;
        this.messageArgs = messageArgs;
    }
}
