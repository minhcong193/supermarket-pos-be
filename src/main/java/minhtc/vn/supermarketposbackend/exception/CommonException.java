package minhtc.vn.supermarketposbackend.exception;

import lombok.Getter;

@Getter
public class CommonException extends RuntimeException {
    private final CommonErrorCode errorCode;
    private final Object[] messageArgs;

    public CommonException(CommonErrorCode errorCode, Object... args) {
        this.errorCode = errorCode;
        this.messageArgs = args;
    }

}
