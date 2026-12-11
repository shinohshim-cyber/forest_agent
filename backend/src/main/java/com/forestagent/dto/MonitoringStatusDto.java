package com.forestagent.dto;

import java.time.Instant;

public record MonitoringStatusDto(String implementationStatus, boolean enabled, boolean executionAllowed,
        String disabledReason, boolean timerRegistered, String evaluationPolicyVersion, Cycle lastCycle,
        com.forestagent.service.MonitoringTrial.Snapshot trial) {
    public record Cycle(Instant startedAt, Instant finishedAt, String status, int selected, int completed,
            int reused, int failed, int httpAttempts, String errorCode) {}
}
