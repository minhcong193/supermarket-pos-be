package minhtc.vn.supermarketposbackend.service.impl;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.repository.ProductUnitInventoryRepository;
import minhtc.vn.supermarketposbackend.service.ProductUnitInventoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductUnitInventoryServiceImpl implements ProductUnitInventoryService {

    private final ProductUnitInventoryRepository productUnitInventoryRepository;
}
