package com.forestagent.service;

import com.forestagent.dto.ModelDto;
import com.forestagent.exception.ApiFailure;
import com.forestagent.repository.PhytoncideModelRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("db")
public class ModelService {
    private final PhytoncideModelRepository repository;

    public ModelService(PhytoncideModelRepository repository) { this.repository = repository; }

    @Transactional(readOnly = true)
    public ModelDto get(String version) {
        if (version == null || !version.matches("[a-zA-Z0-9][a-zA-Z0-9._-]{0,99}")) throw ApiFailure.badRequest();
        var model = repository.findById(version).orElseThrow(() -> new ApiFailure(HttpStatus.NOT_FOUND,
                "MODEL_NOT_FOUND", "등록된 모델이 없습니다."));
        return new ModelDto(model.getModelVersion(), model.getStatus().name(), model.getConfiguration().deepCopy(), model.getSourceUrl());
    }
}
