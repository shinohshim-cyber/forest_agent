package com.forestagent.dto;

import com.fasterxml.jackson.databind.JsonNode;

public record PlanReplanningDto(String planId, String planVersion, boolean isSample, String policyVersion,
        String status, String reason, boolean planWriteApplied, JsonNode evaluation) {
}
