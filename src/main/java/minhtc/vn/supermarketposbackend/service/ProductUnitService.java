package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.ProductUnitCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductUnitUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.ProductUnit;

import java.util.List;

public interface ProductUnitService {

    List<ProductUnit> findAll();

    ProductUnit findById(Long id);

    List<ProductUnit> findAllByProductId(Long productId);

    ProductUnit create(ProductUnitCreateRequest request);

    ProductUnit update(Long id, ProductUnitUpdateRequest request);

    ProductUnit delete(Long id);
}
