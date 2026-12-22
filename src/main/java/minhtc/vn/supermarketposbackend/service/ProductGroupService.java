package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.ProductGroupCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductGroupUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.ProductGroup;

import java.util.List;

public interface ProductGroupService {

    List<ProductGroup> findAll();

    ProductGroup findById(Long id);

    ProductGroup create(ProductGroupCreateRequest request);

    ProductGroup update(Long id, ProductGroupUpdateRequest request);

    ProductGroup delete(Long id, Long transferToGroupId);

    default ProductGroup delete(Long id) {
        return delete(id, null);
    }
}