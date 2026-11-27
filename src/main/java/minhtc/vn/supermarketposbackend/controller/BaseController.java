package minhtc.vn.supermarketposbackend.controller;

import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.service.LocaleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public abstract class BaseController {
    @Autowired
    private LocaleService localeService;

    protected <T> ResponseEntity<BaseResponse<T>> success(T data) {
        String message = localeService.getMessage(CommonErrorCode.SUCCESS.name());
        return ResponseEntity.ok(BaseResponse.success(CommonErrorCode.SUCCESS.getCode(), message, data));
    }

    protected <T> ResponseEntity<BaseResponse<String>> success() {
        String message = localeService.getMessage(CommonErrorCode.SUCCESS.name());
        return ResponseEntity.ok(BaseResponse.success(CommonErrorCode.SUCCESS.getCode(), message, null));
    }
}
