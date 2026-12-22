package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.ReasonRequest;
import minhtc.vn.supermarketposbackend.dto.request.SaleOrderCreateRequest;
import minhtc.vn.supermarketposbackend.dto.response.SaleOrderResponse;
import minhtc.vn.supermarketposbackend.util.OrderPricingEngine;

import java.util.List;

public interface SaleOrderService {

    OrderPricingEngine.OrderCalculation previewPricing(SaleOrderCreateRequest request);

    SaleOrderResponse createOrder(SaleOrderCreateRequest request);

    SaleOrderResponse createOrderWithCredit(SaleOrderCreateRequest request, long returnCreditAmount, boolean updateShiftCash);

    SaleOrderResponse cancelOrder(Long orderId, ReasonRequest request);

    SaleOrderResponse findById(Long id);

    SaleOrderResponse findByCode(String code);

    List<SaleOrderResponse> findAllInScope();
}
