package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.request.ProductCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.entity.Product;
import minhtc.vn.supermarketposbackend.service.ProductService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
@Slf4j
public class ProductController extends BaseController {

    private final ProductService productService;

    @PostMapping
    @PreAuthorize("hasAuthority('product.create')")
    public ResponseEntity<BaseResponse<Product>> create(
            @Valid @RequestBody ProductCreateRequest request) {
        return success(productService.create(request));
    }

    @PostMapping(value = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('product.update')")
    public ResponseEntity<BaseResponse<Product>> uploadImage(@PathVariable Long id,@RequestParam MultipartFile image) throws IOException {
        return success(productService.uploadImage(id, image));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<List<Product>>> getAll() {
        return success(productService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<Product>> getById(@PathVariable Long id) {
        return success(productService.findById(id));
    }

    @GetMapping("/barcode/{barcode}")
    @PreAuthorize("hasAuthority('product.view')")
    public ResponseEntity<BaseResponse<Product>> findByBarcode(@PathVariable String barcode) {
        return success(productService.findByBarcode(barcode));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('product.update')")
    public ResponseEntity<BaseResponse<Product>> update(
            @PathVariable Long id,
            @Valid @RequestBody ProductUpdateRequest request) {
        return success(productService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('product.delete')")
    public ResponseEntity<BaseResponse<Product>> delete(@PathVariable Long id) {
        return success(productService.delete(id));
    }
}
