package com.forestagent.service;

import com.forestagent.config.ForestSources;
import com.forestagent.dto.ForestDetailDto;
import com.forestagent.dto.ForestDto;
import com.forestagent.dto.PageDto;
import com.forestagent.exception.ApiFailure;
import com.forestagent.model.Forest;
import com.forestagent.model.ForestSpecies;
import com.forestagent.model.ForestType;
import com.forestagent.repository.ForestRepository;
import com.forestagent.repository.ForestSpeciesRepository;
import com.forestagent.utils.RequestValues;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("db")
@Transactional(readOnly = true)
public class ForestService {
    private final ForestRepository forests;
    private final ForestSpeciesRepository species;
    private final ForestSources sources;

    public ForestService(ForestRepository forests, ForestSpeciesRepository species, ForestSources sources) {
        this.forests = forests;
        this.species = species;
        this.sources = sources;
    }

    public PageDto<ForestDto> list(String query, int page, int size, boolean sample, boolean internal) {
        RequestValues.page(page, size);
        if (internal && size > 10) throw ApiFailure.badRequest();
        var result = forests.search(sample, RequestValues.query(query, false),
                PageRequest.of(page, size, Sort.by("id").ascending()));
        return new PageDto<>(result.getContent().stream().map(this::dto).toList(), page, size, result.getTotalElements());
    }

    public Forest require(String id, boolean sample) {
        return forests.findByIdAndIsSample(RequestValues.id(id), sample).orElseThrow(ApiFailure::notFound);
    }

    public ForestDetailDto detail(String id, boolean sample) {
        Forest forest = require(id, sample);
        ForestSources.Mapping mapping = sources.forForest(forest.getId());
        String version = mapping == null || !mapping.hasEvidence() ? null : mapping.speciesVersion();
        List<ForestSpecies> rows = version == null || version.isBlank() ? List.of()
                : species.findByForestIdAndDatasetVersionOrderByIdAsc(forest.getId(), version);
        Map<String, BigDecimal> ratios = new LinkedHashMap<>();
        ratios.put("conifer", null);
        ratios.put("broadleaf", null);
        ratios.put("mixed", null);
        ratios.put("unknown", null);
        Integer radius = null;
        String source = null;
        BigDecimal sum = BigDecimal.ZERO;
        for (ForestSpecies row : rows) {
            if (row.getAreaRatio() == null || row.getAreaRatio().signum() < 0
                    || row.getAreaRatio().compareTo(BigDecimal.ONE) > 0
                    || row.getAnalysisRadiusM() == null || row.getAnalysisRadiusM() <= 0
                    || (radius != null && !radius.equals(row.getAnalysisRadiusM()))
                    || (source != null && !source.equals(row.getSourceUrl()))) {
                throw new ApiFailure(HttpStatus.INTERNAL_SERVER_ERROR, "SPECIES_DATA_INVALID",
                        "수종 자료의 분석 범위와 출처를 확인해야 합니다.");
            }
            String key = switch (row.getForestType()) {
                case CONIFER -> "conifer";
                case BROADLEAF -> "broadleaf";
                case MIXED -> "mixed";
                case UNKNOWN -> "unknown";
            };
            ratios.put(key, (ratios.get(key) == null ? BigDecimal.ZERO : ratios.get(key)).add(row.getAreaRatio()));
            sum = sum.add(row.getAreaRatio());
            radius = row.getAnalysisRadiusM();
            source = row.getSourceUrl();
        }
        if (sum.compareTo(new BigDecimal("1.000001")) > 0) {
            throw new ApiFailure(HttpStatus.INTERNAL_SERVER_ERROR, "SPECIES_DATA_INVALID", "수종 면적이 중복되었습니다.");
        }
        if (!rows.isEmpty() && sum.subtract(BigDecimal.ONE).abs().compareTo(new BigDecimal("0.000001")) <= 0) {
            ratios.replaceAll((key, value) -> value == null ? BigDecimal.ZERO : value);
        }
        return new ForestDetailDto(forest.getId().toString(), forest.getName(), forest.getAddress(),
                forest.getLatitude(), forest.getLongitude(), forest.getOperatingInfo(), forest.getSourceUrl(),
                forest.getSourceUpdatedAt(), forest.getIsSample(), rows.isEmpty() ? null : version,
                ratios, radius, source);
    }

    private ForestDto dto(Forest forest) {
        return new ForestDto(forest.getId().toString(), forest.getName(), forest.getAddress(), forest.getLatitude(),
                forest.getLongitude(), forest.getOperatingInfo(), forest.getSourceUrl(),
                forest.getSourceUpdatedAt(), forest.getIsSample());
    }
}
