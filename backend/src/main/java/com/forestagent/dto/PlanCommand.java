package com.forestagent.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.OffsetDateTime;

public record PlanCommand(long forestId, OffsetDateTime startAt, OffsetDateTime endAt,
        JsonNode preferences, boolean isSample, boolean acknowledgeSample, Long sessionId,
        Long recommendationMessageId, Integer recommendationRank, Long expectedVersion) {}
