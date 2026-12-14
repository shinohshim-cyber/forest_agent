package com.forestagent.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;

public record PlanDto(String id, String forestId, String forestName, String sessionId, Instant startAt,
        Instant endAt, String status, String version, JsonNode preferences, String visitScoreId,
        Instant lastEvaluatedAt, Instant createdAt, Instant updatedAt, boolean isSample,
        String storagePolicyVersion, String safetyStatus) {
    @com.fasterxml.jackson.annotation.JsonProperty("purpose")
    public String purpose() { return com.forestagent.service.ObservationTrialPolicy.isTrial(this) ? "OBSERVATION_TRIAL" : "VISIT_PLAN"; }
    @com.fasterxml.jackson.annotation.JsonProperty("trialReference")
    public String trialReference() { return com.forestagent.service.ObservationTrialPolicy.isTrial(this) ? preferences.path("trialReference").asText() : null; }
}
