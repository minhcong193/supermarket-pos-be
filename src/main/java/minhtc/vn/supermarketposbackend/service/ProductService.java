package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.ProductCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductQuickCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BarcodeScanResponse;
import minhtc.vn.supermarketposbackend.dto.response.ProductDeleteResponse;
import minhtc.vn.supermarketposbackend.dto.response.ProductDetailResponse;
import minhtc.vn.supermarketposbackend.entity.Product;
import minhtc.vn.supermarketposbackend.enums.StockStatusFilter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

public interface ProductService {

    List<ProductDetailResponse> findAll(Long branchId, boolean includeInactive);

    ProductDetailResponse findById(Long id, Long branchId);

    Page<ProductDetailResponse> search(
            String keyword,
            Long groupId,
            Long branchId,
            StockStatusFilter stockStatus,
            boolean includeInactive,
            Pageable pageable
    );

    ProductDetailResponse create(ProductCreateRequest request);

    ProductDetailResponse quickCreate(ProductQuickCreateRequest request);

    ProductDetailResponse update(Long id, ProductUpdateRequest request);

    ProductDeleteResponse delete(Long id);

    ProductDetailResponse discontinue(Long id);

    ProductDetailResponse reactivate(Long id);

    Product uploadImage(Long id, MultipartFile image) throws IOException;

    BarcodeScanResponse findByBarcode(String barcode, Long branchId, boolean includeInactive);
}
