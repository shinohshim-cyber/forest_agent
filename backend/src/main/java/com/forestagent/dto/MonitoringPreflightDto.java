package com.forestagent.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record MonitoringPreflightDto(String status, boolean monitoringEnabled, boolean automaticExecutionAllowed,
        boolean mutationsAttempted, boolean externalCallsAttempted, Instant selectedAt, int limit,
        long eligibleCount, int returnedCount, boolean hasMore, Cursor nextCursor,
        Map<String, Long> counts, List<MonitoringTargetDto> targets, String sourceReadiness) {
    public record Cursor(Instant startAt, String id) {}
}
