package com.forestagent.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;

public record PlanDto(String id, String forestId, String forestName, String sessionId, Instant startAt,
        Instant endAt, String status, String version, JsonNode preferences, String visitScoreId,
        Instant lastEvaluatedAt, Instant createdAt, Instant updatedAt, boolean isSample,
        String storagePolicyVersion, String safetyStatus) {}
