package com.forestagent.dto;

import java.time.Instant;

public record NotificationDto(String id, String recommendationId, String planId, String title,
        String message, Instant createdAt, Instant readAt, boolean isSample,
        String evidenceKind, String scenarioId, String proposalPolicyVersion) {
    public NotificationDto(String id, String recommendationId, String planId, String title, String message, Instant createdAt, Instant readAt, boolean isSample) {
        this(id, recommendationId, planId, title, message, createdAt, readAt, isSample, null, null, null);
    }
}
