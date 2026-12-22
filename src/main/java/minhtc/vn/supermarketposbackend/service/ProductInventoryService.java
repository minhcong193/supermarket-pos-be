package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.ProductCostUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductInventoryCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductInventoryUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.ProductInventoryResponse;
import minhtc.vn.supermarketposbackend.entity.ProductInventory;

import java.util.List;

public interface ProductInventoryService {

    List<ProductInventoryResponse> findAll();

    ProductInventoryResponse findById(Long id);

    ProductInventoryResponse findByProductId(Long productId, Long branchId);

    List<ProductInventoryResponse> findAllByProductIdAcrossBranches(Long productId);

    List<ProductInventoryResponse> findAllByBranchId(Long branchId, boolean hasStockOnly);

    ProductInventory getOrCreateEntity(Long productId, Long branchId);

    ProductInventoryResponse create(ProductInventoryCreateRequest request);

    ProductInventoryResponse update(Long id, ProductInventoryUpdateRequest request);

    ProductInventoryResponse updateAverageCost(Long inventoryId, ProductCostUpdateRequest request);

    ProductInventory delete(Long id);
}