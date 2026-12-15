package com.forestagent.service;

import com.forestagent.config.ForestSources;
import com.forestagent.config.SavedEnvironmentReferencePolicy;
import com.forestagent.dto.AirObservationDto;
import com.forestagent.dto.SavedEnvironmentDto;
import com.forestagent.dto.WeatherDto;
import com.forestagent.model.WeatherForecast;
import com.forestagent.repository.AirQualityRepository;
import com.forestagent.repository.WeatherForecastRepository;
import com.forestagent.utils.ForecastTime;
import com.forestagent.utils.RequestValues;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("db")
public class SavedEnvironmentService {
    private final ForestService forests;
    private final ForestSources mappings;
    private final WeatherForecastRepository weather;
    private final AirQualityRepository air;

    public SavedEnvironmentService(ForestService forests, ForestSources mappings,
            WeatherForecastRepository weather, AirQualityRepository air) {
        this.forests = forests;
        this.mappings = mappings;
        this.weather = weather;
        this.air = air;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SavedEnvironmentDto get(String id, OffsetDateTime from, OffsetDateTime to, boolean sample) {
        RequestValues.period(from, to);
        var forest = forests.require(id, sample);
        Instant now = Instant.now();
        var mapping = mappings.forForest(forest.getId());
        boolean evidence = mapping != null && mapping.hasEvidence();
        String grid = evidence && mapping.nx() != null && mapping.ny() != null
                && mapping.nx() >= 1 && mapping.nx() <= 149 && mapping.ny() >= 1 && mapping.ny() <= 253
                ? mapping.nx() + "," + mapping.ny() : null;
        String station = evidence && mapping.stationName() != null && !mapping.stationName().isBlank()
                ? mapping.stationName() : null;
        Instant issued = sample || grid != null ? weather.latestSavedIssue(forest.getId(), sample, grid) : null;
        Instant first = null;
        Instant last = null;
        Instant fetched = null;
        List<WeatherForecast> rows = List.of();
        if (issued != null) {
            var range = weather.savedRange(forest.getId(), sample, grid, issued).getFirst();
            first = (Instant) range[0];
            last = (Instant) range[1];
            fetched = (Instant) range[2];
            rows = weather.savedSlots(forest.getId(), sample, grid, issued, from.toInstant(), to.toInstant(),
                    PageRequest.of(0, 101));
        }
        boolean truncated = rows.size() > 100;
        var slots = rows.stream().limit(100).map(this::weatherDto).toList();
        String freshness = issued == null ? "UNKNOWN" : SavedEnvironmentReferencePolicy.freshness(
                issued, fetched, now, sample, 240);
        // Check fetched timestamps of every returned slot, not just the first row.
        if (!sample && rows.stream().anyMatch(row -> row.getFetchedAt().isAfter(now))) freshness = "INVALID_TIME";
        String weatherReason = !sample && grid == null ? "WEATHER_MAPPING_MISSING"
                : issued == null ? "SAVED_WEATHER_MISSING" : slots.isEmpty() ? "SAVED_PERIOD_MISSING"
                : truncated ? "SAVED_ROW_LIMIT" : null;
        var weatherDto = new SavedEnvironmentDto.Weather(slots.isEmpty() ? "MISSING" : "STORED", weatherReason,
                issued, sample ? null : ForecastTime.latestIssue(now, SavedEnvironmentReferencePolicy.PUBLICATION_DELAY_MINUTES),
                first, last, freshness, SavedEnvironmentReferencePolicy.age(issued, now), grid,
                "https://www.weather.go.kr/", truncated, slots);
        var observations = sample || station != null
                ? air.savedObservation(forest.getId(), sample, station, PageRequest.of(0, 1)) : List.<com.forestagent.model.AirQuality>of();
        var observation = observations.isEmpty() ? null : observations.getFirst();
        var airDto = new SavedEnvironmentDto.Air(observation == null ? "MISSING" : "STORED",
                !sample && station == null ? "AIR_STATION_MAPPING_MISSING" : observation == null ? "SAVED_AIR_MISSING" : null,
                observation == null ? "UNKNOWN" : SavedEnvironmentReferencePolicy.freshness(
                        observation.getObservedAt(), observation.getFetchedAt(), now, sample, 120),
                SavedEnvironmentReferencePolicy.age(observation == null ? null : observation.getObservedAt(), now),
                station, "https://www.airkorea.or.kr/", observation == null ? null : new AirObservationDto(
                        observation.getId().toString(), id, observation.getStationName(), observation.getObservedAt(),
                        observation.getFetchedAt(), observation.getPm10(), observation.getPm25(), observation.getSource(), sample));
        return new SavedEnvironmentDto(id, sample, from.toInstant(), to.toInstant(), now, "STORED_ONLY",
                SavedEnvironmentReferencePolicy.VERSION, false, weatherDto, airDto);
    }

    private WeatherDto weatherDto(WeatherForecast row) {
        return new WeatherDto(row.getId().toString(), row.getForest().getId().toString(), row.getIssuedAt(),
                row.getValidAt(), row.getFetchedAt(), row.getTemperatureC(), row.getHumidityPct(), row.getWindMps(),
                row.getRainMm(), row.getRainProbabilityPct(), row.getSource(), row.getLocationCode(), row.getIsSample());
    }
}
