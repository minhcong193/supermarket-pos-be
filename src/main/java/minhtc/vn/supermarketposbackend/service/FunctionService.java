package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.FunctionRequest;
import minhtc.vn.supermarketposbackend.dto.request.FunctionUpdateRequest;
import minhtc.vn.supermarketposbackend.entity.Function;

import java.util.List;

public interface FunctionService {

    List<Function> findAll();

    Function findById(Long id);

    Function findByCode(String code);

    Function create(FunctionRequest request);

    Function update(Long id, FunctionUpdateRequest request);

    Function delete(Long id);
}
