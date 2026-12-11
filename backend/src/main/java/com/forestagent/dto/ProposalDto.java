package com.forestagent.dto;

import java.time.Instant;

public record ProposalDto(String id, String planId, String basePlanVersion, String forestId, Instant startAt,
        Instant endAt, String oldScoreId, String newScoreId, String environmentVersion, String reason,
        String status, Instant createdAt, Instant expiresAt, Instant decidedAt, boolean isSample,
        String evidenceKind, String scenarioId, String proposalPolicyVersion) {
    public ProposalDto(String id, String planId, String basePlanVersion, String forestId, Instant startAt, Instant endAt,
            String oldScoreId, String newScoreId, String environmentVersion, String reason, String status,
            Instant createdAt, Instant expiresAt, Instant decidedAt, boolean isSample) {
        this(id, planId, basePlanVersion, forestId, startAt, endAt, oldScoreId, newScoreId, environmentVersion, reason,
                status, createdAt, expiresAt, decidedAt, isSample, null, null, null);
    }
}
