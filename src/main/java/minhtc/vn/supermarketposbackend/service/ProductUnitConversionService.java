package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.OrderStockCheckRequest;
import minhtc.vn.supermarketposbackend.dto.request.PurchaseStockReceiveRequest;
import minhtc.vn.supermarketposbackend.dto.request.SaleStockDeductRequest;
import minhtc.vn.supermarketposbackend.dto.response.OrderStockCheckResponse;
import minhtc.vn.supermarketposbackend.dto.response.PurchaseStockReceiveResponse;
import minhtc.vn.supermarketposbackend.dto.response.SaleStockDeductResponse;

public interface ProductUnitConversionService {

    /**
     * HH-03: Kiểm tra tồn kho cộng dồn mọi dòng cùng sản phẩm trong đơn
     * (VD: 1 Thùng + 3 Lon = 27 Lon) và kiểm tra số nguyên theo đơn vị lớn.
     */
    OrderStockCheckResponse checkOrderStock(OrderStockCheckRequest request);

    /**
     * HH-03: Chốt đơn -> trừ tồn theo đơn vị cơ bản (quantity × conversionRate)
     * và in dòng hóa đơn theo đơn vị đã bán (VD: "2 Thùng × 220.000").
     */
    SaleStockDeductResponse deductStockForSale(SaleStockDeductRequest request);

    /**
     * HH-03 & HH-01: Nhập hàng theo đơn vị lớn -> quy đổi tồn về đơn vị cơ bản,
     * tính giá vốn đơn vị cơ bản (VD: 180.000 / 24 = 7.500 đ/lon) và cập nhật giá vốn bình quân.
     */
    PurchaseStockReceiveResponse receiveStockForPurchase(PurchaseStockReceiveRequest request);
}
