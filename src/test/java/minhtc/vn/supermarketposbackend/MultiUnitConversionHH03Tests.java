package minhtc.vn.supermarketposbackend;

import minhtc.vn.supermarketposbackend.dto.request.*;
import minhtc.vn.supermarketposbackend.dto.response.OrderStockCheckResponse;
import minhtc.vn.supermarketposbackend.dto.response.PurchaseStockReceiveResponse;
import minhtc.vn.supermarketposbackend.dto.response.SaleStockDeductResponse;
import minhtc.vn.supermarketposbackend.entity.*;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.*;
import minhtc.vn.supermarketposbackend.service.BranchService;
import minhtc.vn.supermarketposbackend.service.StoreConfigService;
import minhtc.vn.supermarketposbackend.service.impl.ProductUnitConversionServiceImpl;
import minhtc.vn.supermarketposbackend.service.impl.ProductUnitServiceImpl;
import minhtc.vn.supermarketposbackend.util.StockFormatUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
class MultiUnitConversionHH03Tests {

    @Mock private ProductRepository productRepository;
    @Mock private ProductUnitRepository productUnitRepository;
    @Mock private UnitRepository unitRepository;
    @Mock private ProductInventoryRepository productInventoryRepository;
    @Mock private InventoryMovementRepository inventoryMovementRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private BranchService branchService;
    @Mock private StoreConfigService storeConfigService;

    @InjectMocks
    private ProductUnitConversionServiceImpl conversionService;

    @InjectMocks
    private ProductUnitServiceImpl productUnitService;

    private Branch cn01;
    private Product coca;
    private Unit lonUnit;
    private Unit locUnit;
    private Unit thungUnit;
    private ProductUnit puLon;
    private ProductUnit puLoc;
    private ProductUnit puThung;
    private StoreConfig storeNoNegative;

    @BeforeEach
    void setUp() {
        cn01 = Branch.builder().id(1L).code("CN01").name("Chi nhánh 1").isDefault(true).active(true).build();
        coca = Product.builder().id(10L).sku("SP000001").name("Coca-Cola").normalizedName("coca-cola")
                .allowFractionalSale(false).trackInventory(true).active(true).build();
        lonUnit = Unit.builder().id(1L).code("LON").name("Lon").active(true).build();
        locUnit = Unit.builder().id(2L).code("LOC").name("Lốc").active(true).build();
        thungUnit = Unit.builder().id(3L).code("THUNG").name("Thùng").active(true).build();

        puLon = ProductUnit.builder().id(101L).productId(10L).unitId(1L).salePrice(10_000L)
                .conversionRate(1).isBaseUnit(true).isDefaultSale(true).active(true).build();
        puLoc = ProductUnit.builder().id(102L).productId(10L).unitId(2L).salePrice(58_000L)
                .conversionRate(6).isBaseUnit(false).active(true).build();
        puThung = ProductUnit.builder().id(103L).productId(10L).unitId(3L).salePrice(220_000L)
                .conversionRate(24).isBaseUnit(false).isDefaultStockInUnit(true).active(true).build();

        storeNoNegative = StoreConfig.builder().id(1L).name("Shop").allowNegativeStock(false).build();
    }

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void formatStockBreakdown_matchesHH03Examples() {
        // Nghiệm thu HH-03: Tồn 52 Lon (có Thùng 24) -> "52 Lon (= 2 Thùng 4 Lon)"
        List<StockFormatUtils.UnitDescriptor> twoUnits = List.of(
                new StockFormatUtils.UnitDescriptor("Lon", 1, true),
                new StockFormatUtils.UnitDescriptor("Thùng", 24, false)
        );
        assertEquals("52 Lon (= 2 Thùng 4 Lon)",
                StockFormatUtils.formatStockBreakdown(BigDecimal.valueOf(52), twoUnits));

        // Nghiệm thu HH-03: Tồn 58 lon (có Lốc 6, Thùng 24) -> "58 Lon (= 2 Thùng 1 Lốc 4 Lon)"
        List<StockFormatUtils.UnitDescriptor> threeUnits = List.of(
                new StockFormatUtils.UnitDescriptor("Lon", 1, true),
                new StockFormatUtils.UnitDescriptor("Lốc", 6, false),
                new StockFormatUtils.UnitDescriptor("Thùng", 24, false)
        );
        assertEquals("58 Lon (= 2 Thùng 1 Lốc 4 Lon)",
                StockFormatUtils.formatStockBreakdown(BigDecimal.valueOf(58), threeUnits));
    }

    @Test
    void sellTwoCases_deducts48CansFrom96_andFormatsInvoiceLine() {
        // Nghiệm thu HH-03: Lon 10.000; Thùng 24 giá 220.000; tồn 96 lon | bán 2 thùng | tồn còn 48 lon; hóa đơn "2 Thùng × 220.000"
        ProductInventory inv = ProductInventory.builder().id(50L).productId(10L).branchId(1L)
                .quantityOnHand(BigDecimal.valueOf(96)).averageCost(BigDecimal.valueOf(7500)).build();

        when(branchRepository.findById(1L)).thenReturn(Optional.of(cn01));
        when(storeConfigService.getOrCreateEntity()).thenReturn(storeNoNegative);
        when(productRepository.findById(10L)).thenReturn(Optional.of(coca));
        when(productUnitRepository.findById(103L)).thenReturn(Optional.of(puThung));
        when(unitRepository.findById(3L)).thenReturn(Optional.of(thungUnit));
        when(productInventoryRepository.findByProductIdAndBranchId(10L, 1L)).thenReturn(Optional.of(inv));
        when(productUnitRepository.findAllByProductIdAndActiveTrue(10L)).thenReturn(List.of(puLon, puThung));
        when(unitRepository.findAllById(any())).thenReturn(List.of(lonUnit, thungUnit));

        SaleStockDeductResponse res = conversionService.deductStockForSale(
                new SaleStockDeductRequest(1L, "HD001250",
                        List.of(new OrderStockCheckRequest.LineItem(10L, 103L, BigDecimal.valueOf(2))))
        );

        assertEquals(1, res.items().size());
        SaleStockDeductResponse.DeductedLine line = res.items().getFirst();
        assertEquals(BigDecimal.valueOf(48), line.deductedBaseQuantity());
        assertEquals(BigDecimal.valueOf(48), line.remainingBaseQuantity());
        assertEquals("2 Thùng × 220.000", line.invoiceLineLabel());
        assertEquals("48 Lon (= 2 Thùng)", line.formattedRemainingStock());
    }

    @Test
    void checkOrderStock_20CansAvailable_add1Case_reportsExactShortageMessage() {
        // Nghiệm thu HH-03: Tồn 20 lon, không cho bán âm | thêm 1 thùng | báo "Chỉ còn 20 Lon, không đủ 1 Thùng (24 Lon)"
        ProductInventory inv = ProductInventory.builder().id(50L).productId(10L).branchId(1L)
                .quantityOnHand(BigDecimal.valueOf(20)).averageCost(BigDecimal.valueOf(7500)).build();

        when(branchRepository.findById(1L)).thenReturn(Optional.of(cn01));
        when(storeConfigService.getOrCreateEntity()).thenReturn(storeNoNegative);
        when(productRepository.findById(10L)).thenReturn(Optional.of(coca));
        when(productUnitRepository.findById(103L)).thenReturn(Optional.of(puThung));
        when(unitRepository.findById(3L)).thenReturn(Optional.of(thungUnit));
        when(productUnitRepository.findByProductIdAndIsBaseUnitTrueAndActiveTrue(10L)).thenReturn(Optional.of(puLon));
        when(unitRepository.findById(1L)).thenReturn(Optional.of(lonUnit));
        when(productInventoryRepository.findByProductIdAndBranchId(10L, 1L)).thenReturn(Optional.of(inv));

        OrderStockCheckResponse check = conversionService.checkOrderStock(
                new OrderStockCheckRequest(1L, List.of(new OrderStockCheckRequest.LineItem(10L, 103L, BigDecimal.ONE)))
        );

        assertFalse(check.valid());
        assertEquals(1, check.shortages().size());
        assertEquals("Chỉ còn 20 Lon, không đủ 1 Thùng (24 Lon)", check.shortages().getFirst().message());
    }

    @Test
    void checkOrderStock_cumulativeLines_1CasePlus3CansEquals27Cans() {
        // HH-03: Kiểm tra tồn cộng dồn mọi dòng cùng sản phẩm trong đơn (1 Thùng + 3 Lon = 27 lon)
        ProductInventory inv = ProductInventory.builder().id(50L).productId(10L).branchId(1L)
                .quantityOnHand(BigDecimal.valueOf(25)).averageCost(BigDecimal.valueOf(7500)).build();

        when(branchRepository.findById(1L)).thenReturn(Optional.of(cn01));
        when(storeConfigService.getOrCreateEntity()).thenReturn(storeNoNegative);
        when(productRepository.findById(10L)).thenReturn(Optional.of(coca));
        when(productUnitRepository.findById(103L)).thenReturn(Optional.of(puThung));
        when(productUnitRepository.findById(101L)).thenReturn(Optional.of(puLon));
        when(unitRepository.findById(3L)).thenReturn(Optional.of(thungUnit));
        when(unitRepository.findById(1L)).thenReturn(Optional.of(lonUnit));
        when(productUnitRepository.findByProductIdAndIsBaseUnitTrueAndActiveTrue(10L)).thenReturn(Optional.of(puLon));
        when(productInventoryRepository.findByProductIdAndBranchId(10L, 1L)).thenReturn(Optional.of(inv));

        OrderStockCheckResponse check = conversionService.checkOrderStock(
                new OrderStockCheckRequest(1L, List.of(
                        new OrderStockCheckRequest.LineItem(10L, 103L, BigDecimal.ONE),
                        new OrderStockCheckRequest.LineItem(10L, 101L, BigDecimal.valueOf(3))
                ))
        );

        assertFalse(check.valid());
        assertEquals(BigDecimal.valueOf(27), check.shortages().getFirst().requiredBaseQuantity());
    }

    @Test
    void purchaseReceive_1CaseAt180000_calculatesBaseUnitCost7500() {
        // HH-03: Nhập 1 thùng giá 180.000 -> giá vốn tính 7.500 đ/lon
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin", null, List.of(new SimpleGrantedAuthority("product_cost.view")))
        );

        ProductInventory inv = ProductInventory.builder().id(50L).productId(10L).branchId(1L)
                .quantityOnHand(BigDecimal.ZERO).averageCost(BigDecimal.ZERO).build();

        when(branchRepository.findById(1L)).thenReturn(Optional.of(cn01));
        when(productRepository.findById(10L)).thenReturn(Optional.of(coca));
        when(productUnitRepository.findById(103L)).thenReturn(Optional.of(puThung));
        when(unitRepository.findById(3L)).thenReturn(Optional.of(thungUnit));
        when(productInventoryRepository.findByProductIdAndBranchId(10L, 1L)).thenReturn(Optional.of(inv));
        when(productUnitRepository.findAllByProductIdAndActiveTrue(10L)).thenReturn(List.of(puLon, puThung));
        when(unitRepository.findAllById(any())).thenReturn(List.of(lonUnit, thungUnit));

        PurchaseStockReceiveResponse res = conversionService.receiveStockForPurchase(
                new PurchaseStockReceiveRequest(1L, "PN0001",
                        List.of(new PurchaseStockReceiveRequest.PurchaseLineItem(
                                10L, 103L, BigDecimal.ONE, BigDecimal.valueOf(180_000))))
        );

        PurchaseStockReceiveResponse.ReceivedLine line = res.items().getFirst();
        assertEquals(BigDecimal.valueOf(24), line.addedBaseQuantity());
        assertEquals(0, BigDecimal.valueOf(7500).compareTo(line.calculatedBaseUnitCost()));
        assertEquals(0, BigDecimal.valueOf(7500).compareTo(line.newAverageCost()));
        assertEquals("24 Lon (= 1 Thùng)", line.formattedNewStock());
    }

    @Test
    void updateProductUnit_withTransactions_blocksChangingConversionRate() {
        // Nghiệm thu HH-03: Thùng 24 đã có giao dịch | sửa tỉ lệ thành 30 | không cho; gợi ý ngừng dùng và tạo đơn vị mới
        when(productUnitRepository.findById(103L)).thenReturn(Optional.of(puThung));
        when(inventoryMovementRepository.existsBusinessTransactionByProductUnitId(103L)).thenReturn(true);

        ProductUnitUpdateRequest req = new ProductUnitUpdateRequest(
                250_000L, null, 30, false, false, true, true, 0L
        );

        CommonException ex = assertThrows(CommonException.class, () -> productUnitService.update(103L, req));
        assertEquals(CommonErrorCode.PRODUCT_UNIT_HAS_TRANSACTIONS_RATE_LOCKED, ex.getErrorCode());
    }

    @Test
    void createProductUnit_exceeding5ConversionUnits_isBlocked() {
        when(productRepository.findById(10L)).thenReturn(Optional.of(coca));
        when(unitRepository.findById(3L)).thenReturn(Optional.of(thungUnit));
        when(productUnitRepository.countByProductIdAndIsBaseUnitFalseAndActiveTrue(10L)).thenReturn(5L);

        ProductUnitCreateRequest req = new ProductUnitCreateRequest(
                10L, 3L, 220_000L, null, 24, false, false, false
        );

        CommonException ex = assertThrows(CommonException.class, () -> productUnitService.create(req));
        assertEquals(CommonErrorCode.PRODUCT_UNIT_MAX_CONVERSION_LIMIT, ex.getErrorCode());
    }

    @Test
    void largeUnitQuantity_mustBeWholeNumber() {
        when(branchRepository.findById(1L)).thenReturn(Optional.of(cn01));
        when(storeConfigService.getOrCreateEntity()).thenReturn(storeNoNegative);
        when(productRepository.findById(10L)).thenReturn(Optional.of(coca));
        when(productUnitRepository.findById(103L)).thenReturn(Optional.of(puThung));

        CommonException ex = assertThrows(CommonException.class, () -> conversionService.checkOrderStock(
                new OrderStockCheckRequest(1L, List.of(
                        new OrderStockCheckRequest.LineItem(10L, 103L, new BigDecimal("1.5"))))
        ));
        assertEquals(CommonErrorCode.QUANTITY_MUST_BE_INTEGER, ex.getErrorCode());
    }
}
