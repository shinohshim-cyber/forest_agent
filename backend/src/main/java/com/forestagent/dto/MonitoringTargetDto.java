package com.forestagent.dto;

import java.time.Instant;

public record MonitoringTargetDto(String id, String forestId, String version, Instant startAt, Instant endAt) {
}
