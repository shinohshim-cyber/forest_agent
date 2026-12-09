package com.forestagent.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public record ForestDetailDto(String id, String name, String address, Double latitude, Double longitude,
        JsonNode operatingInfo, String sourceUrl, Instant sourceUpdatedAt, boolean isSample,
        String speciesVersion, Map<String, BigDecimal> speciesRatios, Integer analysisRadiusM,
        String speciesSourceUrl) {
}
