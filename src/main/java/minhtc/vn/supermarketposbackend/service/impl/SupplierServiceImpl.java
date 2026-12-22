package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.SupplierRequest;
import minhtc.vn.supermarketposbackend.entity.Supplier;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.SupplierRepository;
import minhtc.vn.supermarketposbackend.service.SupplierService;
import minhtc.vn.supermarketposbackend.util.StringUtils;
import minhtc.vn.supermarketposbackend.util.TaxCodeValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SupplierServiceImpl implements SupplierService {

    private final SupplierRepository supplierRepository;

    @Override
    public List<Supplier> search(String keyword) {
        List<Supplier> all = supplierRepository.findAllByActiveTrueOrderByIdDesc();
        if (keyword == null || keyword.isBlank()) {
            return all;
        }
        String normKw = StringUtils.normalizeProductName(keyword);
        String rawKw = keyword.trim().toLowerCase(Locale.ROOT);
        return all.stream()
                .filter(s -> StringUtils.normalizeProductName(s.getName()).contains(normKw)
                        || (s.getPhone() != null && s.getPhone().contains(rawKw))
                        || s.getCode().toLowerCase(Locale.ROOT).contains(rawKw))
                .toList();
    }

    @Override
    public Supplier findById(Long id) {
        return supplierRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_SUPPLIER_ID));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = Supplier.class)
    public Supplier create(SupplierRequest request) {
        if (!TaxCodeValidator.isValid(request.taxCode())) {
            throw new CommonException(CommonErrorCode.STORE_TAX_CODE_INVALID);
        }
        String code = (request.code() == null || request.code().isBlank())
                ? "NCC%05d".formatted(supplierRepository.count() + 1)
                : request.code().trim();
        if (supplierRepository.existsByCodeIgnoreCase(code)) {
            throw new CommonException(CommonErrorCode.DUPLICATE_SUPPLIER_CODE);
        }
        return supplierRepository.save(Supplier.builder()
                .code(code)
                .name(request.name().trim())
                .phone(trimToNull(request.phone()))
                .email(trimToNull(request.email()))
                .taxCode(TaxCodeValidator.normalize(request.taxCode()))
                .address(trimToNull(request.address()))
                .contactPerson(trimToNull(request.contactPerson()))
                .note(request.note())
                .active(true)
                .build());
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = Supplier.class, id = "#id")
    public Supplier update(Long id, SupplierRequest request) {
        Supplier existing = findById(id);
        if (request.version() != null && !request.version().equals(existing.getVersion())) {
            throw new CommonException(CommonErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        }
        if (!TaxCodeValidator.isValid(request.taxCode())) {
            throw new CommonException(CommonErrorCode.STORE_TAX_CODE_INVALID);
        }
        existing.setName(request.name().trim());
        existing.setPhone(trimToNull(request.phone()));
        existing.setEmail(trimToNull(request.email()));
        existing.setTaxCode(TaxCodeValidator.normalize(request.taxCode()));
        existing.setAddress(trimToNull(request.address()));
        existing.setContactPerson(trimToNull(request.contactPerson()));
        existing.setNote(request.note());
        return supplierRepository.save(existing);
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = Supplier.class, id = "#id")
    public Supplier delete(Long id) {
        Supplier existing = findById(id);
        existing.setActive(false);
        return supplierRepository.save(existing);
    }

    private String trimToNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }
}