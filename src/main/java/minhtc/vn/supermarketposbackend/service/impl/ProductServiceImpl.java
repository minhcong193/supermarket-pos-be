package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.ProductCreateRequest;
import minhtc.vn.supermarketposbackend.dto.request.ProductUpdateRequest;
import minhtc.vn.supermarketposbackend.dto.response.S3FileInfo;
import minhtc.vn.supermarketposbackend.entity.Product;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.ProductGroupRepository;
import minhtc.vn.supermarketposbackend.repository.ProductRepository;
import minhtc.vn.supermarketposbackend.service.AwsS3Service;
import minhtc.vn.supermarketposbackend.service.ProductService;
import minhtc.vn.supermarketposbackend.service.ProductSkuGenerator;
import minhtc.vn.supermarketposbackend.util.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final ProductGroupRepository productGroupRepository;
    private final ProductSkuGenerator productSkuGenerator;
    private final AwsS3Service awsS3Service;

    @Override
    public List<Product> findAll() {
        return productRepository.findAll();
    }

    @Override
    public Product findById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = Product.class)
    public Product create(ProductCreateRequest request) {
        String sku = request.sku() == null ? productSkuGenerator.generate() : request.sku();

        productRepository.findBySkuIgnoreCase(request.sku().trim())
                .ifPresent(p -> {
                    throw new CommonException(CommonErrorCode.DUPLICATE_PRODUCT_SKU);
                });

        String normalizedName = StringUtils.normalizeProductName(request.name());
        if (productRepository.existsByNormalizedNameAndActiveTrue(normalizedName)) {
            throw new CommonException(CommonErrorCode.DUPLICATE_PRODUCT_NAME);
        }

        if (request.groupId() != null) {
            productGroupRepository.findById(request.groupId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_GROUP_ID));
        }

        return productRepository.save(Product.builder()
                .name(request.name().trim())
                .normalizedName(normalizedName)
                .sku(sku)
                .description(request.description())
                .allowFractionalSale(Boolean.TRUE.equals(request.allowFractionalSale()))
                .trackInventory(request.trackInventory() == null || request.trackInventory())
                .groupId(request.groupId())
                .active(true)
                .build());
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = Product.class, id = "#id")
    public Product update(Long id, ProductUpdateRequest request) {
        Product existing = findById(id);

        String normalizedName = StringUtils.normalizeProductName(request.name());
        boolean willBeActive = request.active() != null ? request.active() : existing.getActive();

        if (willBeActive && (!normalizedName.equalsIgnoreCase(existing.getNormalizedName()) || !existing.getActive())) {
            if (productRepository.existsByNormalizedNameAndActiveTrue(normalizedName)) {
                throw new CommonException(CommonErrorCode.DUPLICATE_PRODUCT_NAME);
            }
        }

        if (request.groupId() != null) {
            productGroupRepository.findById(request.groupId())
                    .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_GROUP_ID));
        }

        existing.setName(request.name().trim());
        existing.setNormalizedName(normalizedName);
        existing.setDescription(request.description());
        if (request.allowFractionalSale() != null) {
            existing.setAllowFractionalSale(request.allowFractionalSale());
        }
        if (request.trackInventory() != null) {
            existing.setTrackInventory(request.trackInventory());
        }
        existing.setGroupId(request.groupId());
        if (request.active() != null) {
            existing.setActive(request.active());
        }

        return productRepository.save(existing);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = Product.class, id = "#id")
    public Product delete(Long id) {
        Product existing = findById(id);
        existing.setActive(false);
        return productRepository.save(existing);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = Product.class, id = "#id")
    public Product uploadImage(Long id, MultipartFile image) throws IOException {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_PRODUCT_ID));

        String fileKey = awsS3Service.save(image,
                buildPrefixImageStorage(product),
                StringUtils.normalizeFileName(Objects
                        .requireNonNull(image.getOriginalFilename(), "Filename không được null")));

        product.setImageStorageKey(fileKey);
        return productRepository.save(product);
    }

    @Override
    public Product findByBarcode(String barcode) {
        return null;
    }

    private String buildPrefixImageStorage(Product product) {
        return "product/%d".formatted(product.getId());
    }
}
