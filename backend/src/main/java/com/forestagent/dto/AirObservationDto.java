package com.forestagent.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record AirObservationDto(String id, String forestId, String stationName, Instant observedAt,
        Instant fetchedAt, BigDecimal pm10, BigDecimal pm25, String source, boolean isSample) {
}
