package minhtc.vn.supermarketposbackend.exception;

import jakarta.persistence.OptimisticLockException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.service.LocaleService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.util.StringJoiner;

@ControllerAdvice
@RequiredArgsConstructor
@Slf4j
public class GlobalHandleException {
    private final LocaleService localeService;

    @ExceptionHandler(CommonException.class)
    public ResponseEntity<BaseResponse> handleCommonException(CommonException e) {
        String errorCode = e.getErrorCode().getCode();
        String message = localeService.getMessageWithArgs(errorCode,
                e.getMessageArgs());

        HttpStatus status = switch (e.getErrorCode()) {
            case OPTIMISTIC_LOCK_CONFLICT,
                 PRICE_MISMATCH,
                 INSUFFICIENT_STOCK,
                 SHIFT_REQUIRED,
                 SHIFT_ALREADY_OPEN,
                 ORDER_NOT_RETURNABLE,
                 ORDER_NOT_CANCELLABLE,
                 PURCHASE_CANCEL_BLOCKED,
                 INVALID_STATE -> HttpStatus.CONFLICT;
            case BRANCH_ACCESS_DENIED,
                 BRANCH_OUT_OF_SCOPE,
                 SELF_APPROVAL_DENIED,
                 SHIFT_CLOSE_FORBIDDEN,
                 ORDER_PRICE_OVERRIDE_FORBIDDEN -> HttpStatus.FORBIDDEN;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case DISCOUNT_EXCEEDS,
                 PAYMENT_INSUFFICIENT,
                 RETURN_QTY_EXCEEDS,
                 REASON_REQUIRED,
                 OFFLINE_TIME_EXCEEDED,
                 SHIFT_CLOSE_NOTE_REQUIRED,
                 PURCHASE_ITEMS_REQUIRED,
                 DISPOSAL_REASON_REQUIRED,
                 CASH_OVERPAY_ONLY_FOR_CASH -> HttpStatus.UNPROCESSABLE_ENTITY;
            default -> HttpStatus.BAD_REQUEST;
        };

        return new ResponseEntity<>(BaseResponse.builder()
                .message(message)
                .code(e.getErrorCode().name())
                .result(e.getDetails())
                .status(status.value())
                .build(),
                status);
    }

    @ExceptionHandler({ObjectOptimisticLockingFailureException.class, OptimisticLockException.class})
    public ResponseEntity<BaseResponse> handleOptimisticLockException(Exception e) {
        log.warn("Optimistic lock conflict: {}", e.getMessage());
        String errorCode = CommonErrorCode.OPTIMISTIC_LOCK_CONFLICT.getCode();
        String message = localeService.getMessage(errorCode);
        return new ResponseEntity<>(BaseResponse.builder()
                .message(message)
                .code(errorCode)
                .status(HttpStatus.CONFLICT.value())
                .build(),
                HttpStatus.CONFLICT);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<BaseResponse> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        log.error("Handle MethodArgumentNotValidException: {}", e.getMessage());
        StringJoiner message = new StringJoiner(", ");
        String code = CommonErrorCode.BAD_REQUEST.getCode();
        for (var er: e.getBindingResult().getAllErrors()) {
            var errorMessageCode = er.getDefaultMessage();
            try {
                message.add(localeService.getMessage(CommonErrorCode.valueOf(errorMessageCode).name()));
            } catch (Exception ex) {
                message.add(errorMessageCode != null ? errorMessageCode : localeService.getMessage(CommonErrorCode.BAD_REQUEST.name()));
            }
        }
        return new ResponseEntity<>(BaseResponse.builder()
                .message(message.toString())
                .code(code)
                .status(HttpStatus.BAD_REQUEST.value())
                .build(),
                HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<BaseResponse> handleHttpMessageNotReadableException(HttpMessageNotReadableException e) {
        log.error("Handle HttpMessageNotReadableException: {}", e.getLocalizedMessage());

        return ResponseEntity.badRequest()
                .body(BaseResponse.builder()
                        .status(HttpStatus.BAD_REQUEST.value())
                        .code(CommonErrorCode.BAD_REQUEST.getCode())
                        .message(e.getLocalizedMessage())
                        .build());
    }
}
