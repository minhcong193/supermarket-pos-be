package minhtc.vn.supermarketposbackend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.dto.request.CustomerRequest;
import minhtc.vn.supermarketposbackend.dto.response.BaseResponse;
import minhtc.vn.supermarketposbackend.entity.Customer;
import minhtc.vn.supermarketposbackend.service.CustomerService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/customers")
@RequiredArgsConstructor
public class CustomerController extends BaseController {

    private final CustomerService customerService;

    @GetMapping
    @PreAuthorize("hasAuthority('customer.view')")
    public ResponseEntity<BaseResponse<List<Customer>>> search(
            @RequestParam(required = false) String keyword) {
        return success(customerService.search(keyword));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('customer.view')")
    public ResponseEntity<BaseResponse<Customer>> getById(@PathVariable Long id) {
        return success(customerService.findById(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('customer.create')")
    public ResponseEntity<BaseResponse<Customer>> create(@Valid @RequestBody CustomerRequest request) {
        return success(customerService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('customer.update')")
    public ResponseEntity<BaseResponse<Customer>> update(
            @PathVariable Long id,
            @Valid @RequestBody CustomerRequest request) {
        return success(customerService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('customer.delete')")
    public ResponseEntity<BaseResponse<Customer>> delete(@PathVariable Long id) {
        return success(customerService.anonymizeDelete(id));
    }
}