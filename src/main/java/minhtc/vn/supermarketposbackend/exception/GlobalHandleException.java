package minhtc.vn.supermarketposbackend.exception;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.service.LocaleService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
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

        return new ResponseEntity<>(BaseResponse.builder()
                .message(message)
                .code(errorCode)
                .status(HttpStatus.BAD_REQUEST.value())
                .build(),
                HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<BaseResponse> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        log.error("Handle MethodArgumentNotValidException: {}", e);
        StringJoiner message = new StringJoiner(", ");
        String code = null;
        for (var er: e.getBindingResult().getAllErrors()) {
            var errorMessageCode = er.getDefaultMessage();
            message.add(localeService.getMessage(CommonErrorCode.valueOf(errorMessageCode).name()));
            code = CommonErrorCode.BAD_REQUEST.getCode();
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
