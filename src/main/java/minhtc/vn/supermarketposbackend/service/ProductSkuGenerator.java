package minhtc.vn.supermarketposbackend.service;

import lombok.RequiredArgsConstructor;
import minhtc.vn.supermarketposbackend.repository.ProductRepository;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ProductSkuGenerator {
    private final ProductRepository productRepository;

    private final String FORMAT_SKU = "SP%06d";

    public String generate() {
        Long sequence = productRepository.nextSkuSequence();
        return FORMAT_SKU.formatted(sequence);
    }
}
