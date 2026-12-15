package com.forestagent.dto;

import java.time.Instant;
import java.util.List;

public record SavedEnvironmentDto(String forestId, boolean isSample, Instant from, Instant to,
        Instant readAt, String readMode, String referencePolicyVersion, boolean latestProviderConfirmed,
        Weather weather, Air air) {
    public record Weather(String status, String reason, Instant latestStoredIssuedAt, Instant expectedIssuedAt,
            Instant availableFrom, Instant availableTo, String freshness, Long issueAgeMinutes,
            String locationCode, String sourceUrl, boolean truncated, List<WeatherDto> slots) {}
    public record Air(String status, String reason, String freshness, Long observationAgeMinutes,
            String stationName, String sourceUrl, AirObservationDto observation) {}
}
