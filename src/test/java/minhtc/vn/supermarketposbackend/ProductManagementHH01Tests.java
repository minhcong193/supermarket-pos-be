package minhtc.vn.supermarketposbackend;

import minhtc.vn.supermarketposbackend.dto.request.*;
import minhtc.vn.supermarketposbackend.dto.response.ProductDeleteResponse;
import minhtc.vn.supermarketposbackend.dto.response.ProductDetailResponse;
import minhtc.vn.supermarketposbackend.dto.response.ProductInventoryResponse;
import minhtc.vn.supermarketposbackend.entity.*;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.AwsS3Service;
import minhtc.vn.supermarketposbackend.service.BranchService;
import minhtc.vn.supermarketposbackend.service.ProductSkuGenerator;
import minhtc.vn.supermarketposbackend.service.StoreConfigService;
import minhtc.vn.supermarketposbackend.service.impl.ProductGroupServiceImpl;
import minhtc.vn.supermarketposbackend.service.impl.ProductInventoryServiceImpl;
import minhtc.vn.supermarketposbackend.service.impl.ProductServiceImpl;
import minhtc.vn.supermarketposbackend.util.BarcodeValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductManagementHH01Tests {

    @Mock private ProductRepository productRepository;
    @Mock private ProductGroupRepository productGroupRepository;
    @Mock private ProductUnitRepository productUnitRepository;
    @Mock private UnitRepository unitRepository;
    @Mock private ProductInventoryRepository productInventoryRepository;
    @Mock private InventoryMovementRepository inventoryMovementRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private BranchService branchService;
    @Mock private StoreConfigService storeConfigService;
    @Mock private ProductSkuGenerator productSkuGenerator;
    @Mock private AwsS3Service awsS3Service;

    @InjectMocks
    private ProductServiceImpl productService;

    @InjectMocks
    private ProductGroupServiceImpl productGroupService;

    @InjectMocks
    private ProductInventoryServiceImpl productInventoryService;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createProduct_blankSku_autoGeneratesSkuAndShowsInNotice_andSetsBranchStockCN01_48_CN02_0() {
        // Nghiệm thu HH-01:
        // - SKU để trống -> tự sinh SP000001, hiện trong thông báo
        // - Giá vốn 12.000, giá bán 10.000 -> cảnh báo, vẫn lưu được
        // - Tồn đầu kỳ 48 ở CN01 -> CN01 tồn 48, CN02 tồn 0
        Branch cn01 = Branch.builder().id(1L).code("CN01").name("Chi nhánh 1").isDefault(true).active(true).build();
        Branch cn02 = Branch.builder().id(2L).code("CN02").name("Chi nhánh 2").isDefault(false).active(true).build();
        Unit lonUnit = Unit.builder().id(10L).code("LON").name("Lon").active(true).build();

        when(productSkuGenerator.generate()).thenReturn("SP000001");
        when(productRepository.existsBySkuIgnoreCase("SP000001")).thenReturn(false);
        when(productRepository.existsByNormalizedNameAndActiveTrue("coca cola")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            p.setId(100L);
            return p;
        });
        when(unitRepository.findById(10L)).thenReturn(Optional.of(lonUnit));
        when(productUnitRepository.save(any(ProductUnit.class))).thenAnswer(inv -> {
            ProductUnit pu = inv.getArgument(0);
            pu.setId(200L);
            return pu;
        });
        when(branchRepository.findById(1L)).thenReturn(Optional.of(cn01));
        when(branchRepository.findAllByActiveTrueOrderByIdAsc()).thenReturn(List.of(cn01, cn02));
        when(productInventoryRepository.existsByProductIdAndBranchId(100L, 2L)).thenReturn(false);
        when(productInventoryRepository.save(any(ProductInventory.class))).thenAnswer(inv -> inv.getArgument(0));
        when(productUnitRepository.findAllByProductId(100L)).thenReturn(List.of());
        when(productInventoryRepository.findByProductIdAndBranchId(100L, 1L)).thenReturn(Optional.of(
                ProductInventory.builder().id(300L).productId(100L).branchId(1L)
                        .quantityOnHand(BigDecimal.valueOf(48)).averageCost(BigDecimal.valueOf(12000)).build()
        ));

        ProductCreateRequest req = new ProductCreateRequest(
                "Coca Cola", null, null, false, true, null,
                10L, 10_000L, "8934588012119", // check digit sai -> chỉ cảnh báo
                BigDecimal.valueOf(12_000), BigDecimal.valueOf(48), BigDecimal.valueOf(10), 1L, List.of()
        );

        ProductDetailResponse response = productService.create(req);

        assertEquals("SP000001", response.sku());
        assertTrue(response.skuAutoGenerated());
        assertNotNull(response.notice());
        assertTrue(response.notice().contains("SP000001"));
        // Cảnh báo cả mã vạch sai check digit và giá bán < giá vốn, nhưng vẫn lưu thành công
        assertEquals(2, response.warnings().size());

        ArgumentCaptor<ProductInventory> invCaptor = ArgumentCaptor.forClass(ProductInventory.class);
        verify(productInventoryRepository, times(2)).save(invCaptor.capture());
        List<ProductInventory> savedInvs = invCaptor.getAllValues();
        assertEquals(BigDecimal.valueOf(48), savedInvs.get(0).getQuantityOnHand());
        assertEquals(1L, savedInvs.get(0).getBranchId());
        assertEquals(BigDecimal.ZERO, savedInvs.get(1).getQuantityOnHand());
        assertEquals(2L, savedInvs.get(1).getBranchId());
    }

    @Test
    void createProduct_duplicateBarcode_throwsDuplicateBarcode() {
        // Nghiệm thu HH-01: Đã có sản phẩm mã vạch 8934588012112 -> tạo sản phẩm mới cùng mã -> báo trùng
        assertTrue(BarcodeValidator.hasValidCheckDigit("8934588012112"));
        assertFalse(BarcodeValidator.hasValidCheckDigit("8934588012119"));

        when(productSkuGenerator.generate()).thenReturn("SP000002");
        when(productRepository.existsBySkuIgnoreCase("SP000002")).thenReturn(false);
        when(productRepository.existsByNormalizedNameAndActiveTrue("pepsi")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            p.setId(101L);
            return p;
        });
        when(unitRepository.findById(10L)).thenReturn(Optional.of(Unit.builder().id(10L).code("LON").name("Lon").build()));
        when(productUnitRepository.existsByBarcode("8934588012112")).thenReturn(true);

        ProductCreateRequest req = new ProductCreateRequest(
                "Pepsi", null, null, false, true, null,
                10L, 10_000L, "8934588012112", null, null, null, null, List.of()
        );

        CommonException ex = assertThrows(CommonException.class, () -> productService.create(req));
        assertEquals(CommonErrorCode.DUPLICATE_BARCODE, ex.getErrorCode());
    }

    @Test
    void deleteProduct_withTransactions_discontinuesInsteadOfHardDelete() {
        // Nghiệm thu HH-01: Sản phẩm đã có trong hóa đơn -> bấm Xóa -> chuyển Ngừng kinh doanh
        Product product = Product.builder().id(100L).sku("SP000001").name("Hảo Hảo").normalizedName("hao hao").active(true).build();
        when(productRepository.findById(100L)).thenReturn(Optional.of(product));
        when(inventoryMovementRepository.existsBusinessTransactionByProductId(100L)).thenReturn(true);
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductDeleteResponse res = productService.delete(100L);
        assertFalse(res.hardDeleted());
        assertTrue(res.discontinued());
        assertFalse(product.getActive());
        verify(productRepository, never()).delete(any());
    }

    @Test
    void deleteProduct_withoutTransactions_hardDeletes() {
        Product product = Product.builder().id(101L).sku("SP000002").name("Mới Tạo").normalizedName("moi tao").active(true).build();
        when(productRepository.findById(101L)).thenReturn(Optional.of(product));
        when(inventoryMovementRepository.existsBusinessTransactionByProductId(101L)).thenReturn(false);

        ProductDeleteResponse res = productService.delete(101L);
        assertTrue(res.hardDeleted());
        assertFalse(res.discontinued());
        verify(productRepository).delete(product);
    }

    @Test
    void search_unaccentedKeyword_matchesVietnameseProductName() {
        // HH-01: Tìm theo tên không dấu ("hao hao" ra "Hảo Hảo")
        Product haoHao = Product.builder().id(1L).sku("SP000001").name("Mì Hảo Hảo Tôm Chua Cay")
                .normalizedName("mi hao hao tom chua cay").active(true).build();
        Product coca = Product.builder().id(2L).sku("SP000002").name("Coca-Cola")
                .normalizedName("coca-cola").active(true).build();

        when(productRepository.findAllByActiveTrue()).thenReturn(List.of(haoHao, coca));
        when(productUnitRepository.findAllByBarcodeContainingIgnoreCase("hao hao")).thenReturn(List.of());
        when(productUnitRepository.findAllByProductId(1L)).thenReturn(List.of());
        when(inventoryMovementRepository.existsBusinessTransactionByProductId(1L)).thenReturn(false);

        Page<ProductDetailResponse> page = productService.search("hao hao", null, null, null, false, PageRequest.of(0, 20));
        assertEquals(1, page.getTotalElements());
        assertEquals("Mì Hảo Hảo Tôm Chua Cay", page.getContent().getFirst().name());
    }

    @Test
    void productGroup_enforcesMax2Levels_andRequiresTransferBeforeDelete() {
        ProductGroup level1 = ProductGroup.builder().id(1L).code("G1").name("Cấp 1").parentId(null).active(true).build();
        ProductGroup level2 = ProductGroup.builder().id(2L).code("G2").name("Cấp 2").parentId(1L).active(true).build();

        when(productGroupRepository.findByCodeIgnoreCase("G3")).thenReturn(Optional.empty());
        when(productGroupRepository.findById(2L)).thenReturn(Optional.of(level2));

        CommonException depthEx = assertThrows(CommonException.class,
                () -> productGroupService.create(new ProductGroupCreateRequest(2L, "Cấp 3", "G3", null)));
        assertEquals(CommonErrorCode.PRODUCT_GROUP_MAX_DEPTH, depthEx.getErrorCode());

        // Xóa nhóm còn sản phẩm mà không truyền transferToGroupId -> chặn
        Product p = Product.builder().id(50L).name("SP 1").groupId(2L).build();
        when(productGroupRepository.existsByParentIdAndActiveTrue(2L)).thenReturn(false);
        when(productRepository.findAllByGroupId(2L)).thenReturn(List.of(p));

        CommonException hasProductsEx = assertThrows(CommonException.class,
                () -> productGroupService.delete(2L, null));
        assertEquals(CommonErrorCode.PRODUCT_GROUP_HAS_PRODUCTS, hasProductsEx.getErrorCode());

        // Truyền transferToGroupId = 1 -> chuyển sản phẩm sang nhóm 1 rồi xóa nhóm 2
        when(productGroupRepository.findById(1L)).thenReturn(Optional.of(level1));
        when(productGroupRepository.save(any(ProductGroup.class))).thenAnswer(inv -> inv.getArgument(0));
        ProductGroup deleted = productGroupService.delete(2L, 1L);
        assertFalse(deleted.getActive());
        assertEquals(1L, p.getGroupId());
    }

    @Test
    void costVisibility_hiddenForCashier_visibleForAdmin_andManualUpdateRequiresReason() {
        Branch cn01 = Branch.builder().id(1L).code("CN01").name("CN1").isDefault(true).active(true).build();
        ProductInventory inv = ProductInventory.builder().id(10L).productId(1L).branchId(1L)
                .quantityOnHand(BigDecimal.valueOf(50)).averageCost(BigDecimal.valueOf(8500)).version(0L).build();

        when(productRepository.findById(1L)).thenReturn(Optional.of(Product.builder().id(1L).name("Coca").build()));
        when(branchRepository.findById(1L)).thenReturn(Optional.of(cn01));
        when(productInventoryRepository.findByProductIdAndBranchId(1L, 1L)).thenReturn(Optional.of(inv));
        when(productUnitRepository.findAllByProductIdAndActiveTrue(1L)).thenReturn(List.of());

        // Thu ngân (không có product_cost.view) -> không thấy giá vốn
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("cashier", null, List.of(new SimpleGrantedAuthority("product.view")))
        );
        ProductInventoryResponse cashierView = productInventoryService.findByProductId(1L, 1L);
        assertNull(cashierView.averageCost());

        // Admin (có product_cost.view) -> thấy giá vốn
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin", null, List.of(new SimpleGrantedAuthority("product_cost.view")))
        );
        ProductInventoryResponse adminView = productInventoryService.findByProductId(1L, 1L);
        assertEquals(BigDecimal.valueOf(8500), adminView.averageCost());

        // Sửa giá vốn thiếu lý do -> bị chặn
        CommonException reasonEx = assertThrows(CommonException.class,
                () -> productInventoryService.updateAverageCost(10L,
                        new ProductCostUpdateRequest(1L, 1L, BigDecimal.valueOf(9000), "   ", 0L)));
        assertEquals(CommonErrorCode.COST_UPDATE_REASON_BLANK, reasonEx.getErrorCode());
    }
}
