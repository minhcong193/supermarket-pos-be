package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.ExchangeOrderRequest;
import minhtc.vn.supermarketposbackend.dto.request.ReturnOrderCreateRequest;
import minhtc.vn.supermarketposbackend.dto.response.ExchangeOrderResponse;
import minhtc.vn.supermarketposbackend.dto.response.ReturnOrderResponse;

import java.util.List;

public interface ReturnOrderService {

    ReturnOrderResponse createReturn(ReturnOrderCreateRequest request);

    ExchangeOrderResponse exchange(ExchangeOrderRequest request);

    ReturnOrderResponse findById(Long id);

    List<ReturnOrderResponse> findByOriginalOrderId(Long originalOrderId);

    List<ReturnOrderResponse> findAllInScope();
}
