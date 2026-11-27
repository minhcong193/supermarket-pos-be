package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.ProductCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.Product;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

public interface ProductService {

    List<Product> findAll();

    Product findById(Long id);

    Product create(ProductCreateRequest request);

    Product update(Long id, ProductUpdateRequest request);

    Product delete(Long id);

    Product uploadImage(Long id, MultipartFile image) throws IOException;

    Product findByBarcode(String barcode);
}
