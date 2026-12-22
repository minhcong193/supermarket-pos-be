package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.request.*;
import minhtc.vn.supermarketposbackend.dto.response.*;
import minhtc.vn.supermarketposbackend.service.StoreConfigService;
import minhtc.vn.supermarketposbackend.util.RoundingCalculator;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/v1/store")
@RequiredArgsConstructor
@Slf4j
public class StoreConfigController extends BaseController {

    private final StoreConfigService storeConfigService;

    @GetMapping
    @PreAuthorize("hasAuthority('store.view')")
    public ResponseEntity<BaseResponse<StoreConfigResponse>> getStoreConfig() {
        return success(storeConfigService.getStoreConfig());
    }

    @PutMapping
    @PreAuthorize("hasAuthority('store.update')")
    public ResponseEntity<BaseResponse<StoreConfigResponse>> updateStoreConfig(
            @Valid @RequestBody StoreConfigUpdateRequest request) {
        Long id = storeConfigService.getOrCreateEntity().getId();
        return success(storeConfigService.update(id, request));
    }

    @PostMapping(value = "/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('store.update')")
    public ResponseEntity<BaseResponse<StoreConfigResponse>> uploadLogo(
            @RequestParam("logo") MultipartFile logo) throws IOException {
        Long id = storeConfigService.getOrCreateEntity().getId();
        return success(storeConfigService.uploadLogo(id, logo));
    }

    @PostMapping("/onboarding/step1")
    @PreAuthorize("hasAuthority('store.update')")
    public ResponseEntity<BaseResponse<StoreConfigResponse>> onboardingStep1(
            @Valid @RequestBody StoreOnboardingStep1Request request) {
        Long id = storeConfigService.getOrCreateEntity().getId();
        return success(storeConfigService.completeOnboardingStep1(id, request));
    }

    @PostMapping("/onboarding/step2")
    @PreAuthorize("hasAuthority('store.update')")
    public ResponseEntity<BaseResponse<OnboardingSeedResultResponse>> onboardingStep2(
            @Valid @RequestBody StoreOnboardingStep2Request request) {
        Long id = storeConfigService.getOrCreateEntity().getId();
        return success(storeConfigService.completeOnboardingStep2(id, request));
    }

    @PostMapping("/onboarding/step3")
    @PreAuthorize("hasAuthority('store.update')")
    public ResponseEntity<BaseResponse<StoreConfigResponse>> onboardingStep3(
            @Valid @RequestBody StoreOnboardingStep3Request request) {
        Long id = storeConfigService.getOrCreateEntity().getId();
        return success(storeConfigService.completeOnboardingStep3(id, request));
    }

    @PostMapping("/onboarding/complete")
    @PreAuthorize("hasAuthority('store.update')")
    public ResponseEntity<BaseResponse<StoreConfigResponse>> completeOnboarding() {
        Long id = storeConfigService.getOrCreateEntity().getId();
        return success(storeConfigService.completeOnboarding(id));
    }

    @PostMapping("/onboarding/skip")
    @PreAuthorize("hasAuthority('store.update')")
    public ResponseEntity<BaseResponse<StoreConfigResponse>> skipOnboarding() {
        Long id = storeConfigService.getOrCreateEntity().getId();
        return success(storeConfigService.skipOnboarding(id));
    }

    @GetMapping("/onboarding/checklist")
    @PreAuthorize("hasAuthority('store.view')")
    public ResponseEntity<BaseResponse<OnboardingChecklistResponse>> getOnboardingChecklist() {
        return success(storeConfigService.getOnboardingChecklist());
    }

    @PostMapping("/test-print")
    @PreAuthorize("hasAuthority('store.view')")
    public ResponseEntity<BaseResponse<TestPrintResponse>> testPrint() {
        return success(storeConfigService.generateTestPrint());
    }

    @GetMapping("/pos-config")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<StoreConfigSnapshot>> getPosConfigSnapshot() {
        return success(storeConfigService.getPosConfigSnapshot());
    }

    @PostMapping("/calculate-rounding")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<RoundingCalculator.RoundingResult>> calculateRounding(
            @Valid @RequestBody RoundingCalculationRequest request) {
        return success(storeConfigService.calculateOrderRounding(request.orderTotal()));
    }
}
