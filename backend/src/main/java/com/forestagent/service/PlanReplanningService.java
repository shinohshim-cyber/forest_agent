package com.forestagent.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.forestagent.client.AiAnalysisClient;
import com.forestagent.dto.PlanReplanningDto;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("db")
public class PlanReplanningService {
    private final PlanEvaluationService evaluations;

    public PlanReplanningService(PlanEvaluationService evaluations) {
        this.evaluations = evaluations;
    }

    public PlanReplanningDto request(String id, JsonNode body, String requestId) {
        // Re-evaluate current server evidence, including the locked version check, before reusing any log.
        JsonNode evaluation = evaluations.evaluate(id, body, requestId);
        if (!"UNKNOWN".equals(evaluation.path("status").asText())
                || !"SUCCESS".equals(evaluation.path("executionStatus").asText())
                || evaluation.path("requiresReplan").asBoolean(true)) throw AiAnalysisClient.invalid();
        // No verified risk/candidate provider is approved. Never convert UNKNOWN into a candidate.
        return new PlanReplanningDto(evaluation.path("planId").asText(), evaluation.path("planVersion").asText(),
                evaluation.path("isSample").booleanValue(), PlanEvaluationStore.POLICY,
                "UNAVAILABLE", "REPLAN_NOT_JUSTIFIED", false, evaluation);
    }
}
