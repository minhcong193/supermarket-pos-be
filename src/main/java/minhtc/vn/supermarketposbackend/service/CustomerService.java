package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.CustomerRequest;
import minhtc.vn.supermarketposbackend.entity.Customer;

import java.util.List;

public interface CustomerService {

    List<Customer> search(String keyword);

    Customer findById(Long id);

    Customer create(CustomerRequest request);

    Customer update(Long id, CustomerRequest request);

    Customer anonymizeDelete(Long id);
}