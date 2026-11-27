package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.ProductInventoryCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductInventoryUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.ProductInventory;

import java.util.List;

public interface ProductInventoryService {

    List<ProductInventory> findAll();

    ProductInventory findById(Long id);

    ProductInventory findByProductId(Long productId);

    ProductInventory create(ProductInventoryCreateRequest request);

    ProductInventory update(Long id, ProductInventoryUpdateRequest request);

    ProductInventory delete(Long id);
}
