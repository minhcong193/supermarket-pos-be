package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.ProductUnitCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductUnitUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.ProductUnit;
import minhtc.vn.supermarketposbackend.dto.response.ProductUnitDetailResponse;
import minhtc.vn.supermarketposbackend.dto.response.SuggestedPriceResponse;

import java.util.List;

public interface ProductUnitService {

    List<ProductUnitDetailResponse> findAll();

    ProductUnitDetailResponse findById(Long id);

    List<ProductUnitDetailResponse> findAllByProductId(Long productId, boolean includeInactive);

    SuggestedPriceResponse suggestSalePrice(Long productId, Integer conversionRate);

    ProductUnitDetailResponse create(ProductUnitCreateRequest request);

    ProductUnitDetailResponse update(Long id, ProductUnitUpdateRequest request);

    ProductUnitDetailResponse deactivate(Long id);

    ProductUnitDetailResponse delete(Long id);
}
