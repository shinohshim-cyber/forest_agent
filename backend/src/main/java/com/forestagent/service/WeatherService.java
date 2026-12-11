package com.forestagent.service;

import com.forestagent.client.WeatherClient;
import com.forestagent.config.ExternalApiProperties;
import com.forestagent.config.ForestSources;
import com.forestagent.dto.UnavailableDto;
import com.forestagent.dto.WeatherDto;
import com.forestagent.model.WeatherForecast;
import com.forestagent.repository.WeatherForecastRepository;
import com.forestagent.utils.ForecastTime;
import com.forestagent.utils.RequestValues;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("db")
public class WeatherService {
    private final ForestService forests;
    private final ForestSources mappings;
    private final WeatherForecastRepository repository;
    private final WeatherClient client;
    private final ExternalApiProperties config;
    private final EnvironmentStore store;

    public WeatherService(ForestService forests, ForestSources mappings, WeatherForecastRepository repository,
            WeatherClient client, ExternalApiProperties config, EnvironmentStore store) {
        this.forests = forests;
        this.mappings = mappings;
        this.repository = repository;
        this.client = client;
        this.config = config;
        this.store = store;
    }

    public Object get(String id, OffsetDateTime from, OffsetDateTime to, boolean sample) {
        return get(id, from, to, sample, null, null);
    }
    public Object get(String id, OffsetDateTime from, OffsetDateTime to, boolean sample,
            MonitoringBudget.Plan monitoring, MonitoringCollection collection) {
        if (monitoring != null || collection != null) {
            com.forestagent.config.MonitoringExecutionGate.requireApproved();
            if (monitoring == null || collection == null || sample) throw new IllegalArgumentException("Invalid monitoring collection");
            monitoring.checkWork();
        }
        RequestValues.period(from, to);
        var forest = forests.require(id, sample);
        if (sample) {
            List<WeatherForecast> rows = rows(forest.getId(), true, from, to);
            if (rows.isEmpty()) return UnavailableDto.of("SAMPLE_WEATHER_MISSING", true);
            Instant latest = rows.getFirst().getIssuedAt();
            return rows.stream().filter(row -> row.getIssuedAt().equals(latest)).map(this::dto).toList();
        }
        var mapping = mappings.forForest(forest.getId());
        if (mapping == null || !mapping.hasEvidence() || mapping.nx() == null || mapping.ny() == null
                || mapping.nx() < 1 || mapping.ny() < 1 || mapping.nx() > 149 || mapping.ny() > 253) {
            return UnavailableDto.of("WEATHER_MAPPING_MISSING", false);
        }
        Integer delay = config.publicationDelay();
        Integer maxAge = config.weatherMaxAge();
        if (delay == null || maxAge == null) return UnavailableDto.of("FRESHNESS_POLICY_NOT_CONFIGURED", false);
        Instant now = Instant.now();
        Instant issued = ForecastTime.latestIssue(now, delay);
        if (Duration.between(issued, now).compareTo(Duration.ofMinutes(maxAge)) > 0) {
            return UnavailableDto.of("WEATHER_ISSUE_STALE", false);
        }
        // Refresh explicitly on demand. Never fall back to an older successful response.
        List<WeatherClient.Slot> slots;
        if (monitoring == null) {
            slots = client.fetch(mapping, issued);
            if (!slots.isEmpty()) store.weather(forest.getId(), slots, Instant.now());
        } else {
            slots = collection.weather(new MonitoringCollection.WeatherKey(forest.getId(), mapping.mappingVersion(), mapping.nx(), mapping.ny(), issued), () -> {
                var fetched = client.fetch(mapping, issued, monitoring);
                monitoring.reserveRows(MonitoringBudget.Rows.SNAPSHOT, fetched.size());
                if (!fetched.isEmpty()) store.weather(forest.getId(), fetched, Instant.now());
                return fetched;
            });
            monitoring.checkWork();
        }
        if (slots.isEmpty()) return UnavailableDto.of("WEATHER_NOT_PROVIDED", false);
        List<WeatherForecast> stored = rows(forest.getId(), false, from, to).stream()
                .filter(row -> row.getIssuedAt().equals(issued) && WeatherClient.SOURCE.equals(row.getSource()))
                .toList();
        List<WeatherClient.Slot> requested = slots.stream().filter(slot -> !slot.validAt().isBefore(from.toInstant())
                && slot.validAt().isBefore(to.toInstant())).toList();
        if (requested.isEmpty()) return UnavailableDto.of("FORECAST_RANGE_UNAVAILABLE", false);
        for (WeatherClient.Slot slot : requested) {
            WeatherForecast saved = stored.stream().filter(row -> row.getValidAt().equals(slot.validAt())).findFirst().orElse(null);
            if (saved == null || !same(saved.getTemperatureC(), slot.temperature())
                    || !same(saved.getHumidityPct(), slot.humidity()) || !same(saved.getWindMps(), slot.wind())
                    || !same(saved.getRainMm(), slot.rain()) || !same(saved.getRainProbabilityPct(), slot.probability())
                    || !saved.getLocationCode().equals(slot.locationCode())) {
                return UnavailableDto.of("WEATHER_REVISION_CONFLICT", false);
            }
        }
        return stored.stream().filter(row -> requested.stream().anyMatch(slot -> slot.validAt().equals(row.getValidAt())))
                .sorted(Comparator.comparing(WeatherForecast::getValidAt)).map(this::dto).toList();
    }

    private boolean same(BigDecimal left, BigDecimal right) {
        return left == null ? right == null : right != null && left.compareTo(right) == 0;
    }

    private List<WeatherForecast> rows(Long id, boolean sample, OffsetDateTime from, OffsetDateTime to) {
        return repository.findByForestIdAndIsSampleAndValidAtGreaterThanEqualAndValidAtLessThanOrderByIssuedAtDescValidAtAsc(
                id, sample, from.toInstant(), to.toInstant());
    }

    private WeatherDto dto(WeatherForecast row) {
        return new WeatherDto(row.getId().toString(), row.getForest().getId().toString(), row.getIssuedAt(),
                row.getValidAt(), row.getFetchedAt(), row.getTemperatureC(), row.getHumidityPct(), row.getWindMps(),
                row.getRainMm(), row.getRainProbabilityPct(), row.getSource(), row.getLocationCode(), row.getIsSample());
    }
}
