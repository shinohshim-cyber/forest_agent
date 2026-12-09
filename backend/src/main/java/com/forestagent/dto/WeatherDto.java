package com.forestagent.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record WeatherDto(String id, String forestId, Instant issuedAt, Instant validAt, Instant fetchedAt,
        BigDecimal temperatureC, BigDecimal humidityPct, BigDecimal windMps, BigDecimal rainMm,
        BigDecimal rainProbabilityPct, String source, String locationCode, boolean isSample) {
}
