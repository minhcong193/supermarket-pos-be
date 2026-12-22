package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.*;
import minhtc.vn.supermarketposbackend.dto.response.*;
import minhtc.vn.supermarketposbackend.entity.ProductGroup;
import minhtc.vn.supermarketposbackend.entity.StoreConfig;
import minhtc.vn.supermarketposbackend.entity.Unit;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.enums.BusinessType;
import minhtc.vn.supermarketposbackend.enums.PaperSize;
import minhtc.vn.supermarketposbackend.enums.VatMode;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.AwsS3Service;
import minhtc.vn.supermarketposbackend.service.BranchOperationalGuard;
import minhtc.vn.supermarketposbackend.service.StoreConfigService;
import minhtc.vn.supermarketposbackend.util.RoundingCalculator;
import minhtc.vn.supermarketposbackend.util.StringUtils;
import minhtc.vn.supermarketposbackend.util.TaxCodeValidator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StoreConfigServiceImpl implements StoreConfigService {

    private static final long MAX_LOGO_SIZE_BYTES = 2L * 1024L * 1024L;
    private static final Set<String> ALLOWED_LOGO_CONTENT_TYPES = Set.of("image/png", "image/jpeg", "image/jpg");
    private static final int POS_SYNC_INTERVAL_SECONDS = 60;

    private final StoreConfigRepository storeConfigRepository;
    private final ProductGroupRepository productGroupRepository;
    private final UnitRepository unitRepository;
    private final ProductRepository productRepository;
    private final ProductInventoryRepository productInventoryRepository;
    private final EmployeeRepository employeeRepository;
    private final BranchOperationalGuard branchOperationalGuard;
    private final AwsS3Service awsS3Service;

    @Value("${app.r2.cdn-base-url:}")
    private String cdnBaseUrl;

    @Override
    @Transactional
    public StoreConfig getOrCreateEntity() {
        return storeConfigRepository.findFirstByOrderByIdAsc()
                .orElseGet(() -> storeConfigRepository.save(StoreConfig.builder()
                        .name("Cửa hàng mặc định")
                        .roundingUnit(100)
                        .allowNegativeStock(false)
                        .vatMode(VatMode.NOT_APPLICABLE)
                        .requireShiftOpen(true)
                        .paperSize(PaperSize.K80)
                        .autoPrintAfterPayment(true)
                        .posAutoLockMinutes(10)
                        .maxActiveBranches(1)
                        .setupStep(0)
                        .setupCompleted(false)
                        .setupSkipped(false)
                        .build()));
    }

    @Override
    @Transactional
    public StoreConfigResponse getStoreConfig() {
        return toResponse(getOrCreateEntity());
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = StoreConfig.class, id = "#id")
    public StoreConfigResponse update(Long id, StoreConfigUpdateRequest request) {
        StoreConfig existing = storeConfigRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_STORE_CONFIG));

        checkVersion(existing.getVersion(), request.version());
        validateTaxCode(request.taxCode());

        if (request.roundingUnit() != null && !RoundingCalculator.isAllowedRoundingUnit(request.roundingUnit())) {
            throw new CommonException(CommonErrorCode.STORE_ROUNDING_UNIT_INVALID);
        }

        existing.setName(request.name().trim());
        existing.setPhone(trimToNull(request.phone()));
        existing.setProvince(trimToNull(request.province()));
        existing.setWard(trimToNull(request.ward()));
        existing.setAddressDetail(trimToNull(request.addressDetail()));
        existing.setTaxCode(TaxCodeValidator.normalize(request.taxCode()));

        if (request.businessType() != null) {
            existing.setBusinessType(request.businessType());
        }
        if (request.roundingUnit() != null) {
            existing.setRoundingUnit(request.roundingUnit());
        }
        if (request.allowNegativeStock() != null) {
            existing.setAllowNegativeStock(request.allowNegativeStock());
        }
        if (request.vatMode() != null) {
            existing.setVatMode(request.vatMode());
        }
        if (request.requireShiftOpen() != null) {
            existing.setRequireShiftOpen(request.requireShiftOpen());
        }
        if (request.paperSize() != null) {
            existing.setPaperSize(request.paperSize());
        }
        if (request.autoPrintAfterPayment() != null) {
            existing.setAutoPrintAfterPayment(request.autoPrintAfterPayment());
        }
        if (request.posAutoLockMinutes() != null) {
            existing.setPosAutoLockMinutes(request.posAutoLockMinutes());
        }
        if (request.maxActiveBranches() != null) {
            existing.setMaxActiveBranches(request.maxActiveBranches());
        }

        return toResponse(storeConfigRepository.save(existing));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = StoreConfig.class, id = "#id")
    public StoreConfigResponse uploadLogo(Long id, MultipartFile logo) throws IOException {
        StoreConfig existing = storeConfigRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_STORE_CONFIG));

        if (logo == null || logo.isEmpty()) {
            throw new CommonException(CommonErrorCode.BAD_REQUEST);
        }
        String contentType = logo.getContentType();
        if (contentType == null || !ALLOWED_LOGO_CONTENT_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new CommonException(CommonErrorCode.STORE_LOGO_INVALID_TYPE);
        }
        if (logo.getSize() > MAX_LOGO_SIZE_BYTES) {
            throw new CommonException(CommonErrorCode.STORE_LOGO_SIZE_EXCEEDED);
        }

        String originalName = logo.getOriginalFilename() != null ? logo.getOriginalFilename() : "logo.png";
        String fileKey = awsS3Service.save(logo, "store/" + existing.getId(), StringUtils.normalizeFileName(originalName));
        existing.setLogoStorageKey(fileKey);

        return toResponse(storeConfigRepository.save(existing));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = StoreConfig.class, id = "#id")
    public StoreConfigResponse completeOnboardingStep1(Long id, StoreOnboardingStep1Request request) {
        StoreConfig existing = storeConfigRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_STORE_CONFIG));

        validateTaxCode(request.taxCode());

        existing.setName(request.name().trim());
        existing.setPhone(trimToNull(request.phone()));
        existing.setProvince(trimToNull(request.province()));
        existing.setWard(trimToNull(request.ward()));
        existing.setAddressDetail(trimToNull(request.addressDetail()));
        existing.setTaxCode(TaxCodeValidator.normalize(request.taxCode()));
        existing.setSetupStep(Math.max(existing.getSetupStep(), 1));

        return toResponse(storeConfigRepository.save(existing));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = StoreConfig.class, id = "#id")
    public OnboardingSeedResultResponse completeOnboardingStep2(Long id, StoreOnboardingStep2Request request) {
        StoreConfig existing = storeConfigRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_STORE_CONFIG));

        BusinessType businessType = request.businessType();
        existing.setBusinessType(businessType);
        existing.setSetupStep(Math.max(existing.getSetupStep(), 2));
        storeConfigRepository.save(existing);

        List<String> createdGroups = seedProductGroups(businessType);
        List<String> createdUnits = seedUnits(businessType);

        return new OnboardingSeedResultResponse(
                businessType,
                createdGroups.size(),
                createdUnits.size(),
                createdGroups,
                createdUnits
        );
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = StoreConfig.class, id = "#id")
    public StoreConfigResponse completeOnboardingStep3(Long id, StoreOnboardingStep3Request request) {
        StoreConfig existing = storeConfigRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_STORE_CONFIG));

        existing.setPaperSize(request.paperSize());
        if (request.autoPrintAfterPayment() != null) {
            existing.setAutoPrintAfterPayment(request.autoPrintAfterPayment());
        }
        existing.setSetupStep(Math.max(existing.getSetupStep(), 3));

        return toResponse(storeConfigRepository.save(existing));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = StoreConfig.class, id = "#id")
    public StoreConfigResponse completeOnboarding(Long id) {
        StoreConfig existing = storeConfigRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_STORE_CONFIG));
        existing.setSetupStep(4);
        existing.setSetupCompleted(true);
        existing.setSetupSkipped(false);
        return toResponse(storeConfigRepository.save(existing));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = StoreConfig.class, id = "#id")
    public StoreConfigResponse skipOnboarding(Long id) {
        StoreConfig existing = storeConfigRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_STORE_CONFIG));
        existing.setSetupSkipped(true);
        return toResponse(storeConfigRepository.save(existing));
    }

    @Override
    @Transactional
    public OnboardingChecklistResponse getOnboardingChecklist() {
        StoreConfig store = getOrCreateEntity();

        boolean hasProducts = productRepository.count() > 0;
        boolean hasInitialStock = productInventoryRepository.existsByQuantityOnHandGreaterThan(BigDecimal.ZERO);
        boolean hasInvitedStaff = employeeRepository.count() > 1;
        boolean hasFirstOrder = branchOperationalGuard.hasAnyCompletedOrder();

        List<OnboardingChecklistResponse.ChecklistItem> items = List.of(
                new OnboardingChecklistResponse.ChecklistItem("add_product", "Thêm sản phẩm đầu tiên", hasProducts, "/api/v1/products"),
                new OnboardingChecklistResponse.ChecklistItem("initial_stock", "Nhập tồn kho ban đầu", hasInitialStock, "/api/v1/product-inventories"),
                new OnboardingChecklistResponse.ChecklistItem("invite_staff", "Mời nhân viên", hasInvitedStaff, "/api/v1/employees"),
                new OnboardingChecklistResponse.ChecklistItem("first_order", "Bán đơn hàng đầu tiên", hasFirstOrder, "/api/v1/orders")
        );

        return new OnboardingChecklistResponse(
                store.getSetupStep(),
                store.getSetupCompleted(),
                store.getSetupSkipped(),
                hasProducts,
                hasInitialStock,
                hasInvitedStaff,
                hasFirstOrder,
                items
        );
    }

    @Override
    @Transactional
    public TestPrintResponse generateTestPrint() {
        StoreConfig store = getOrCreateEntity();
        String fullAddress = buildFullAddress(store.getAddressDetail(), store.getWard(), store.getProvince());
        String divider = store.getPaperSize() == PaperSize.K58 ? "------------------------" : "--------------------------------";

        List<String> lines = new ArrayList<>();
        lines.add(store.getName());
        if (fullAddress != null) {
            lines.add("ĐC: " + fullAddress);
        }
        if (store.getPhone() != null) {
            lines.add("ĐT: " + store.getPhone());
        }
        if (store.getTaxCode() != null) {
            lines.add("MST: " + store.getTaxCode());
        }
        lines.add(divider);
        lines.add("HOA DON IN THU (" + store.getPaperSize().name() + ")");
        lines.add("1 Lon Coca-Cola x 10.000 = 10.000");
        lines.add(divider);
        lines.add("TONG CONG: 10.000 d");
        lines.add("Cam on quy khach!");

        return new TestPrintResponse(
                store.getName(),
                store.getPhone(),
                fullAddress,
                store.getTaxCode(),
                store.getPaperSize(),
                lines,
                LocalDateTime.now()
        );
    }

    @Override
    @Transactional
    public StoreConfigSnapshot getPosConfigSnapshot() {
        StoreConfig store = getOrCreateEntity();
        return new StoreConfigSnapshot(
                store.getName(),
                store.getPhone(),
                buildFullAddress(store.getAddressDetail(), store.getWard(), store.getProvince()),
                store.getTaxCode(),
                buildLogoUrl(store.getLogoStorageKey()),
                store.getRoundingUnit(),
                store.getAllowNegativeStock(),
                store.getVatMode(),
                store.getRequireShiftOpen(),
                store.getPaperSize(),
                store.getAutoPrintAfterPayment(),
                store.getPosAutoLockMinutes(),
                store.getVersion(),
                store.getUpdatedAt(),
                POS_SYNC_INTERVAL_SECONDS
        );
    }

    @Override
    @Transactional
    public RoundingCalculator.RoundingResult calculateOrderRounding(long orderTotal) {
        StoreConfig store = getOrCreateEntity();
        int roundingUnit = store.getRoundingUnit() != null ? store.getRoundingUnit() : 0;
        return RoundingCalculator.calculate(orderTotal, roundingUnit);
    }

    private List<String> seedProductGroups(BusinessType businessType) {
        List<String[]> templates = switch (businessType) {
            case GROCERY, MINI_MART -> List.of(
                    new String[]{"DO_UONG", "Đồ uống"},
                    new String[]{"BANH_KEO", "Bánh kẹo"},
                    new String[]{"THUC_PHAM_KHO", "Thực phẩm khô"},
                    new String[]{"GIA_VI", "Gia vị"},
                    new String[]{"HOA_MY_PHAM", "Hóa mỹ phẩm"}
            );
            case FASHION -> List.of(
                    new String[]{"AO", "Áo"},
                    new String[]{"QUAN", "Quần"},
                    new String[]{"PHU_KIEN", "Phụ kiện"}
            );
            case FNB -> List.of(
                    new String[]{"DO_UONG", "Đồ uống"},
                    new String[]{"DO_AN", "Đồ ăn"},
                    new String[]{"TOPPING", "Topping"}
            );
            case PHARMACY -> List.of(
                    new String[]{"THUOC_KHONG_KE_DON", "Thuốc không kê đơn"},
                    new String[]{"THUC_PHAM_CHUC_NANG", "Thực phẩm chức năng"},
                    new String[]{"VAT_TU_Y_TE", "Vật tư y tế"}
            );
            case OTHER -> List.<String[]>of(
                    new String[]{"HANG_HOA_CHUNG", "Hàng hóa chung"}
            );
        };

        List<String> created = new ArrayList<>();
        for (String[] tpl : templates) {
            if (!productGroupRepository.existsByCodeIgnoreCase(tpl[0])) {
                productGroupRepository.save(ProductGroup.builder()
                        .code(tpl[0])
                        .name(tpl[1])
                        .active(true)
                        .build());
                created.add(tpl[1]);
            }
        }
        return created;
    }

    private List<String> seedUnits(BusinessType businessType) {
        List<String[]> templates = switch (businessType) {
            case GROCERY, MINI_MART -> List.of(
                    new String[]{"CAI", "Cái"},
                    new String[]{"LON", "Lon"},
                    new String[]{"CHAI", "Chai"},
                    new String[]{"GOI", "Gói"},
                    new String[]{"HOP", "Hộp"},
                    new String[]{"LOC", "Lốc"},
                    new String[]{"THUNG", "Thùng"},
                    new String[]{"KG", "Kg"}
            );
            case FASHION -> List.of(
                    new String[]{"CAI", "Cái"},
                    new String[]{"BO", "Bộ"},
                    new String[]{"DOI", "Đôi"}
            );
            case FNB -> List.of(
                    new String[]{"LY", "Ly"},
                    new String[]{"PHAN", "Phần"},
                    new String[]{"CHAI", "Chai"},
                    new String[]{"LON", "Lon"}
            );
            case PHARMACY -> List.of(
                    new String[]{"VIEN", "Viên"},
                    new String[]{"VI", "Vỉ"},
                    new String[]{"HOP", "Hộp"},
                    new String[]{"CHAI", "Chai"}
            );
            case OTHER -> List.of(
                    new String[]{"CAI", "Cái"},
                    new String[]{"HOP", "Hộp"},
                    new String[]{"THUNG", "Thùng"}
            );
        };

        List<String> created = new ArrayList<>();
        for (String[] tpl : templates) {
            boolean existsByCode = unitRepository.findByCodeIgnoreCase(tpl[0]).isPresent();
            boolean existsByName = unitRepository.findByNameIgnoreCase(tpl[1]).isPresent();
            if (!existsByCode && !existsByName) {
                unitRepository.save(Unit.builder()
                        .code(tpl[0])
                        .name(tpl[1])
                        .active(true)
                        .build());
                created.add(tpl[1]);
            }
        }
        return created;
    }

    private void validateTaxCode(String taxCode) {
        if (!TaxCodeValidator.isValid(taxCode)) {
            throw new CommonException(CommonErrorCode.STORE_TAX_CODE_INVALID);
        }
    }

    private void checkVersion(Long currentVersion, Long requestedVersion) {
        if (requestedVersion != null && !requestedVersion.equals(currentVersion)) {
            throw new CommonException(CommonErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        }
    }

    private StoreConfigResponse toResponse(StoreConfig entity) {
        return new StoreConfigResponse(
                entity.getId(),
                entity.getName(),
                entity.getPhone(),
                entity.getProvince(),
                entity.getWard(),
                entity.getAddressDetail(),
                buildFullAddress(entity.getAddressDetail(), entity.getWard(), entity.getProvince()),
                entity.getTaxCode(),
                entity.getLogoStorageKey(),
                buildLogoUrl(entity.getLogoStorageKey()),
                entity.getBusinessType(),
                entity.getRoundingUnit(),
                entity.getAllowNegativeStock(),
                entity.getVatMode(),
                entity.getRequireShiftOpen(),
                entity.getPaperSize(),
                entity.getAutoPrintAfterPayment(),
                entity.getPosAutoLockMinutes(),
                entity.getMaxActiveBranches(),
                entity.getSetupStep(),
                entity.getSetupCompleted(),
                entity.getSetupSkipped(),
                entity.getVersion(),
                entity.getUpdatedAt()
        );
    }

    private String buildLogoUrl(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return null;
        }
        if (cdnBaseUrl == null || cdnBaseUrl.isBlank()) {
            return storageKey;
        }
        return cdnBaseUrl.endsWith("/") ? cdnBaseUrl + storageKey : cdnBaseUrl + "/" + storageKey;
    }

    public static String buildFullAddress(String detail, String ward, String province) {
        List<String> parts = new ArrayList<>();
        if (detail != null && !detail.isBlank()) {
            parts.add(detail.trim());
        }
        if (ward != null && !ward.isBlank()) {
            parts.add(ward.trim());
        }
        if (province != null && !province.isBlank()) {
            parts.add(province.trim());
        }
        return parts.isEmpty() ? null : String.join(", ", parts);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
