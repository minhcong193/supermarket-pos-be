package minhtc.vn.supermarketposbackend;

import minhtc.vn.supermarketposbackend.dto.request.BranchCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.BranchDeactivateRequest;
import minhtc.vn.supermarketposbackend.dto.request.StoreConfigUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BranchDeactivateCheckResponse;
import minhtc.vn.supermarketposbackend.dto.response.BranchResponse;
import minhtc.vn.supermarketposbackend.dto.response.StoreConfigSnapshot;
import minhtc.vn.supermarketposbackend.entity.Branch;
import minhtc.vn.supermarketposbackend.entity.StoreConfig;
import minhtc.vn.supermarketposbackend.entity.Warehouse;
import minhtc.vn.supermarketposbackend.enums.PaperSize;
import minhtc.vn.supermarketposbackend.enums.VatMode;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.AwsS3Service;
import minhtc.vn.supermarketposbackend.service.BranchCodeGenerator;
import minhtc.vn.supermarketposbackend.service.BranchOperationalGuard;
import minhtc.vn.supermarketposbackend.service.StoreConfigService;
import minhtc.vn.supermarketposbackend.service.impl.BranchServiceImpl;
import minhtc.vn.supermarketposbackend.service.impl.StoreConfigServiceImpl;
import minhtc.vn.supermarketposbackend.util.RoundingCalculator;
import minhtc.vn.supermarketposbackend.util.TaxCodeValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StoreAndBranchHT04Tests {

    @Mock private StoreConfigRepository storeConfigRepository;
    @Mock private ProductGroupRepository productGroupRepository;
    @Mock private UnitRepository unitRepository;
    @Mock private ProductRepository productRepository;
    @Mock private ProductInventoryRepository productInventoryRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private BranchOperationalGuard branchOperationalGuard;
    @Mock private AwsS3Service awsS3Service;

    @InjectMocks
    private StoreConfigServiceImpl storeConfigService;

    @Mock private BranchRepository branchRepository;
    @Mock private WarehouseRepository warehouseRepository;
    @Mock private EmployeeBranchRepository employeeBranchRepository;
    @Mock private StoreConfigService storeConfigServiceMock;
    @Mock private BranchCodeGenerator branchCodeGenerator;

    @InjectMocks
    private BranchServiceImpl branchService;

    private StoreConfig defaultStore;

    @BeforeEach
    void setUp() {
        defaultStore = StoreConfig.builder()
                .id(1L)
                .name("Shop A")
                .roundingUnit(1000)
                .allowNegativeStock(false)
                .vatMode(VatMode.NOT_APPLICABLE)
                .requireShiftOpen(true)
                .paperSize(PaperSize.K80)
                .autoPrintAfterPayment(true)
                .posAutoLockMinutes(10)
                .maxActiveBranches(1)
                .version(1L)
                .build();
    }

    @Test
    void rounding_45600_withUnit1000_roundsTo46000WithPlus400Label() {
        // Nghiệm thu HT-04: Làm tròn 1.000 đ | đơn tổng 45.600 đ | khách trả 46.000 đ, hóa đơn ghi "Làm tròn +400 đ"
        RoundingCalculator.RoundingResult result = RoundingCalculator.calculate(45_600L, 1000);
        assertEquals(46_000L, result.roundedTotal());
        assertEquals(400L, result.roundingAmount());
        assertEquals("Làm tròn +400 đ", result.roundingLabel());

        // Đúng giữa (half-up): 45.500 -> 46.000
        RoundingCalculator.RoundingResult half = RoundingCalculator.calculate(45_500L, 1000);
        assertEquals(46_000L, half.roundedTotal());
        assertEquals(500L, half.roundingAmount());
        assertEquals("Làm tròn +500 đ", half.roundingLabel());

        // Dưới giữa: 45.400 -> 45.000
        RoundingCalculator.RoundingResult down = RoundingCalculator.calculate(45_400L, 1000);
        assertEquals(45_000L, down.roundedTotal());
        assertEquals(-400L, down.roundingAmount());
        assertEquals("Làm tròn -400 đ", down.roundingLabel());
    }

    @Test
    void taxCodeValidation_accepts10_10Dash3_and12Digits() {
        assertTrue(TaxCodeValidator.isValid("0123456789"));
        assertTrue(TaxCodeValidator.isValid("0123456789-001"));
        assertTrue(TaxCodeValidator.isValid("012345678912"));
        assertTrue(TaxCodeValidator.isValid(null));
        assertFalse(TaxCodeValidator.isValid("12345"));
        assertFalse(TaxCodeValidator.isValid("0123456789-01"));
    }

    @Test
    void renameStore_oldSnapshotKeepsShopA_newSnapshotHasShopB() {
        // Nghiệm thu HT-04: Đổi tên cửa hàng "Shop A" -> "Shop B" | in lại đơn cũ vẫn in "Shop A"
        when(storeConfigRepository.findFirstByOrderByIdAsc()).thenReturn(Optional.of(defaultStore));
        StoreConfigSnapshot oldOrderSnapshot = storeConfigService.getPosConfigSnapshot();
        assertEquals("Shop A", oldOrderSnapshot.storeName());
        assertEquals(60, oldOrderSnapshot.syncIntervalSeconds());

        when(storeConfigRepository.findById(1L)).thenReturn(Optional.of(defaultStore));
        when(storeConfigRepository.save(any(StoreConfig.class))).thenAnswer(inv -> inv.getArgument(0));

        storeConfigService.update(1L, new StoreConfigUpdateRequest(
                "Shop B", null, null, null, null, null, null,
                1000, false, VatMode.NOT_APPLICABLE, true, PaperSize.K80, true, 10, 1, 1L
        ));

        StoreConfigSnapshot newOrderSnapshot = storeConfigService.getPosConfigSnapshot();
        assertEquals("Shop B", newOrderSnapshot.storeName());
        // Snapshot đã lưu kèm đơn cũ không bị thay đổi
        assertEquals("Shop A", oldOrderSnapshot.storeName());
    }

    @Test
    void updateStore_withStaleVersion_throwsOptimisticLockConflict() {
        when(storeConfigRepository.findById(1L)).thenReturn(Optional.of(defaultStore));
        StoreConfigUpdateRequest staleReq = new StoreConfigUpdateRequest(
                "Shop B", null, null, null, null, null, null,
                100, false, VatMode.NOT_APPLICABLE, true, PaperSize.K80, true, 10, 1, 0L
        );

        CommonException ex = assertThrows(CommonException.class, () -> storeConfigService.update(1L, staleReq));
        assertEquals(CommonErrorCode.OPTIMISTIC_LOCK_CONFLICT, ex.getErrorCode());
    }

    @Test
    void uploadLogo_rejectsNonPngJpgOrOver2Mb() {
        when(storeConfigRepository.findById(1L)).thenReturn(Optional.of(defaultStore));

        MockMultipartFile gifFile = new MockMultipartFile("logo", "logo.gif", "image/gif", new byte[10]);
        CommonException typeEx = assertThrows(CommonException.class, () -> storeConfigService.uploadLogo(1L, gifFile));
        assertEquals(CommonErrorCode.STORE_LOGO_INVALID_TYPE, typeEx.getErrorCode());

        MockMultipartFile hugePng = new MockMultipartFile("logo", "logo.png", "image/png", new byte[2 * 1024 * 1024 + 1]);
        CommonException sizeEx = assertThrows(CommonException.class, () -> storeConfigService.uploadLogo(1L, hugePng));
        assertEquals(CommonErrorCode.STORE_LOGO_SIZE_EXCEEDED, sizeEx.getErrorCode());
    }

    @Test
    void createSecondBranch_whenLimitIs1_throwsBranchLimitExceeded() {
        // Nghiệm thu HT-04: Giới hạn 1 chi nhánh | Admin thêm chi nhánh thứ 2 | báo vượt giới hạn gói
        when(storeConfigServiceMock.getOrCreateEntity()).thenReturn(defaultStore);
        when(branchRepository.countByActiveTrue()).thenReturn(1L);

        BranchCreateRequest req = new BranchCreateRequest("Chi nhánh 2", "0909123456", "TP.HCM", "Phường 1", null, false);
        CommonException ex = assertThrows(CommonException.class, () -> branchService.create(req));
        assertEquals(CommonErrorCode.BRANCH_LIMIT_EXCEEDED, ex.getErrorCode());
    }

    @Test
    void createBranch_createsBranchWithAutoCodeAndAccompanyingWarehouse() {
        defaultStore.setMaxActiveBranches(2);
        when(storeConfigServiceMock.getOrCreateEntity()).thenReturn(defaultStore);
        when(branchRepository.countByActiveTrue()).thenReturn(1L);
        when(branchRepository.existsByNameIgnoreCase("Chi nhánh 2")).thenReturn(false);
        when(branchRepository.count()).thenReturn(1L);
        when(branchCodeGenerator.generate()).thenReturn("CN02");
        when(branchRepository.save(any(Branch.class))).thenAnswer(inv -> {
            Branch b = inv.getArgument(0);
            b.setId(2L);
            return b;
        });
        when(warehouseRepository.save(any(Warehouse.class))).thenAnswer(inv -> {
            Warehouse w = inv.getArgument(0);
            w.setId(20L);
            return w;
        });

        BranchResponse response = branchService.create(
                new BranchCreateRequest("Chi nhánh 2", "0909123456", "TP.HCM", "Phường 1", null, false)
        );
        assertEquals("CN02", response.code());
        assertEquals("KHO-CN02", response.warehouseCode());
        assertEquals(20L, response.warehouseId());
    }

    @Test
    void deactivateBranch_with12ProductsInStock_blocksAndReportsExactCountAndLink() {
        // Nghiệm thu HT-04: Chi nhánh còn 12 sản phẩm tồn | Admin ngừng chi nhánh | không cho, hiện "Còn 12 sản phẩm có tồn" kèm link
        Branch branch2 = Branch.builder().id(2L).code("CN02").name("Chi nhánh 2").isDefault(false).active(true).build();
        when(branchRepository.findById(2L)).thenReturn(Optional.of(branch2));
        when(branchRepository.countByActiveTrue()).thenReturn(2L);
        when(productInventoryRepository.countProductsWithNonZeroStockByBranchId(2L)).thenReturn(12L);
        when(branchOperationalGuard.countOpenShifts(2L)).thenReturn(0L);
        when(branchOperationalGuard.countPendingStockDocuments(2L)).thenReturn(0L);
        when(employeeBranchRepository.countExclusiveActiveEmployeesByBranchId(2L)).thenReturn(0L);

        BranchDeactivateCheckResponse check = branchService.checkDeactivateConditions(2L);
        assertFalse(check.canDeactivate());

        BranchDeactivateCheckResponse.DeactivateCondition invCond = check.conditions().stream()
                .filter(c -> c.key().equals("zero_inventory"))
                .findFirst().orElseThrow();
        assertFalse(invCond.passed());
        assertEquals("Còn 12 sản phẩm có tồn", invCond.detail());
        assertEquals("/api/v1/product-inventories/branch/2?hasStock=true", invCond.actionLink());

        CommonException ex = assertThrows(CommonException.class,
                () -> branchService.deactivate(2L, new BranchDeactivateRequest("Chi nhánh 2")));
        assertEquals(CommonErrorCode.BRANCH_DEACTIVATE_NOT_ALLOWED, ex.getErrorCode());
        assertTrue(ex.getMessageArgs()[0].toString().contains("Còn 12 sản phẩm có tồn"));
    }
}
