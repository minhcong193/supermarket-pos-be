package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.*;
import minhtc.vn.supermarketposbackend.dto.response.*;
import minhtc.vn.supermarketposbackend.entity.StoreConfig;
import minhtc.vn.supermarketposbackend.util.RoundingCalculator;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

public interface StoreConfigService {

    StoreConfig getOrCreateEntity();

    StoreConfigResponse getStoreConfig();

    StoreConfigResponse update(Long id, StoreConfigUpdateRequest request);

    StoreConfigResponse uploadLogo(Long id, MultipartFile logo) throws IOException;

    StoreConfigResponse completeOnboardingStep1(Long id, StoreOnboardingStep1Request request);

    OnboardingSeedResultResponse completeOnboardingStep2(Long id, StoreOnboardingStep2Request request);

    StoreConfigResponse completeOnboardingStep3(Long id, StoreOnboardingStep3Request request);

    StoreConfigResponse completeOnboarding(Long id);

    StoreConfigResponse skipOnboarding(Long id);

    OnboardingChecklistResponse getOnboardingChecklist();

    TestPrintResponse generateTestPrint();

    StoreConfigSnapshot getPosConfigSnapshot();

    RoundingCalculator.RoundingResult calculateOrderRounding(long orderTotal);
}