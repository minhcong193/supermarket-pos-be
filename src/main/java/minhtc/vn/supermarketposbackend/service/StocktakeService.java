package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.StocktakeRequest;
import minhtc.vn.supermarketposbackend.dto.response.StocktakeResponse;

import java.util.List;

public interface StocktakeService {

    StocktakeResponse create(StocktakeRequest request);

    StocktakeResponse updateCounting(Long id, StocktakeRequest request);

    StocktakeResponse approve(Long id);

    StocktakeResponse cancel(Long id);

    StocktakeResponse findById(Long id);

    List<StocktakeResponse> findAllInScope();
}