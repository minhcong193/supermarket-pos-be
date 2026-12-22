package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.annotation.Audited;
import minhtc.vn.supermarketposbackend.dto.request.CustomerRequest;
import minhtc.vn.supermarketposbackend.entity.Customer;
import minhtc.vn.supermarketposbackend.enums.AuditAction;
import minhtc.vn.supermarketposbackend.exception.CommonErrorCode;
import minhtc.vn.supermarketposbackend.exception.CommonException;
import minhtc.vn.supermarketposbackend.repository.CustomerRepository;
import minhtc.vn.supermarketposbackend.service.CustomerService;
import minhtc.vn.supermarketposbackend.util.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomerServiceImpl implements CustomerService {

    private final CustomerRepository customerRepository;

    @Override
    public List<Customer> search(String keyword) {
        List<Customer> all = customerRepository.findAllByActiveTrueOrderByIdDesc();
        if (keyword == null || keyword.isBlank()) {
            return all;
        }
        String normKw = StringUtils.normalizeProductName(keyword);
        String rawKw = keyword.trim().toLowerCase(Locale.ROOT);
        return all.stream()
                .filter(c -> StringUtils.normalizeProductName(c.getName()).contains(normKw)
                        || (c.getPhone() != null && c.getPhone().contains(rawKw))
                        || c.getCode().toLowerCase(Locale.ROOT).contains(rawKw))
                .toList();
    }

    @Override
    public Customer findById(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new CommonException(CommonErrorCode.NOT_EXISTS_CUSTOMER_ID));
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.CREATE, entityClass = Customer.class)
    public Customer create(CustomerRequest request) {
        String code = (request.code() == null || request.code().isBlank())
                ? "KH%06d".formatted(customerRepository.count() + 1)
                : request.code().trim();
        if (customerRepository.existsByCodeIgnoreCase(code)) {
            throw new CommonException(CommonErrorCode.DUPLICATE_CUSTOMER_CODE);
        }
        return customerRepository.save(Customer.builder()
                .code(code)
                .name(request.name().trim())
                .phone(trimToNull(request.phone()))
                .email(trimToNull(request.email()))
                .address(trimToNull(request.address()))
                .note(request.note())
                .anonymized(false)
                .active(true)
                .build());
    }

    @Override
    @Transactional
    @Audited(action = AuditAction.UPDATE, entityClass = Customer.class, id = "#id")
    public Customer update(Long id, CustomerRequest request) {
        Customer existing = findById(id);
        if (request.version() != null && !request.version().equals(existing.getVersion())) {
            throw new CommonException(CommonErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        }
        existing.setName(request.name().trim());
        existing.setPhone(trimToNull(request.phone()));
        existing.setEmail(trimToNull(request.email()));
        existing.setAddress(trimToNull(request.address()));
        existing.setNote(request.note());
        return customerRepository.save(existing);
    }

    /**
     * Mục 5 (customer.delete): xóa bằng cách ẩn danh hóa, giữ nguyên hóa đơn.
     */
    @Override
    @Transactional
    @Audited(action = AuditAction.DELETE, entityClass = Customer.class, id = "#id")
    public Customer anonymizeDelete(Long id) {
        Customer existing = findById(id);
        existing.setName("Khách hàng đã xóa #" + existing.getId());
        existing.setPhone(null);
        existing.setEmail(null);
        existing.setAddress(null);
        existing.setNote(null);
        existing.setAnonymized(true);
        existing.setActive(false);
        return customerRepository.save(existing);
    }

    private String trimToNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }
}