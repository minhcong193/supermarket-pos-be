package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.SupplierRequest;
import minhtc.vn.supermarketposbackend.entity.Supplier;

import java.util.List;

public interface SupplierService {

    List<Supplier> search(String keyword);

    Supplier findById(Long id);

    Supplier create(SupplierRequest request);

    Supplier update(Long id, SupplierRequest request);

    Supplier delete(Long id);
}