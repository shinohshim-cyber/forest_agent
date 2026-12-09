package com.forestagent.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;

public record ForestDto(String id, String name, String address, Double latitude, Double longitude,
        JsonNode operatingInfo, String sourceUrl, Instant sourceUpdatedAt, boolean isSample) {
}
