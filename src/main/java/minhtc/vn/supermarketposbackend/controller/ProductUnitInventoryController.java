package minhtc.vn.supermarketposbackend.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.service.ProductUnitInventoryService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/product-unit-inventories")
@RequiredArgsConstructor
@Slf4j
public class ProductUnitInventoryController extends BaseController {

    private final ProductUnitInventoryService productUnitInventoryService;
}
