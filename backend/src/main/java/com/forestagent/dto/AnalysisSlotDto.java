package com.forestagent.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.List;

public record AnalysisSlotDto(String forestId, Instant validAt, Object weather, Object airObservation,
        JsonNode phytoncide, JsonNode visitScore, String safetyStatus, List<String> warnings) {}
