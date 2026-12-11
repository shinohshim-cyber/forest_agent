package com.forestagent.service;

import com.forestagent.client.AirQualityClient;
import com.forestagent.config.ExternalApiProperties;
import com.forestagent.config.ForestSources;
import com.forestagent.dto.AirObservationDto;
import com.forestagent.dto.UnavailableDto;
import com.forestagent.model.AirQuality;
import com.forestagent.repository.AirQualityRepository;
import com.forestagent.utils.RequestValues;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("db")
public class AirQualityService {
    private final ForestService forests;
    private final ForestSources mappings;
    private final AirQualityRepository repository;
    private final AirQualityClient client;
    private final ExternalApiProperties config;
    private final EnvironmentStore store;

    public AirQualityService(ForestService forests, ForestSources mappings, AirQualityRepository repository,
            AirQualityClient client, ExternalApiProperties config, EnvironmentStore store) {
        this.forests = forests;
        this.mappings = mappings;
        this.repository = repository;
        this.client = client;
        this.config = config;
        this.store = store;
    }

    public Object get(String id, boolean sample) {
        return get(id, sample, null, null);
    }
    public Object get(String id, boolean sample, MonitoringBudget.Plan monitoring, MonitoringCollection collection) {
        if (monitoring != null || collection != null) {
            com.forestagent.config.MonitoringExecutionGate.requireApproved();
            if (monitoring == null || collection == null || sample) throw new IllegalArgumentException("Invalid monitoring collection");
            monitoring.checkWork();
        }
        var forest = forests.require(id, sample);
        if (sample) {
            var rows = repository.findTop20ByForestIdAndIsSampleOrderByObservedAtDescIdDesc(forest.getId(), true);
            return rows.isEmpty() ? UnavailableDto.of("SAMPLE_AIR_MISSING", true) : dto(rows.getFirst());
        }
        var mapping = mappings.forForest(forest.getId());
        if (mapping == null || !mapping.hasEvidence() || mapping.stationName() == null || mapping.stationName().isBlank()) {
            return UnavailableDto.of("AIR_STATION_MAPPING_MISSING", false);
        }
        Integer maxAge = config.airMaxAge();
        if (maxAge == null) return UnavailableDto.of("FRESHNESS_POLICY_NOT_CONFIGURED", false);
        var observation = monitoring == null ? client.fetch(mapping.stationName())
                : collection.air(new MonitoringCollection.AirKey(forest.getId(), mapping.mappingVersion(), mapping.stationName()), () -> {
                    var value = client.fetch(mapping.stationName(), monitoring);
                    if (value != null && !value.observedAt().isAfter(Instant.now())) {
                        monitoring.reserveRows(MonitoringBudget.Rows.SNAPSHOT, 1);
                        store.air(forest.getId(), value, Instant.now());
                    }
                    return value;
                });
        if (monitoring != null) monitoring.checkWork();
        if (observation == null) return UnavailableDto.of("AIR_NOT_PROVIDED", false);
        Instant now = Instant.now();
        if (observation.observedAt().isAfter(now)) return UnavailableDto.of("OBSERVATION_TIME_INVALID", false);
        if (monitoring == null) store.air(forest.getId(), observation, now);
        if (Duration.between(observation.observedAt(), now).compareTo(Duration.ofMinutes(maxAge)) > 0) {
            return UnavailableDto.of("AIR_OBSERVATION_STALE", false);
        }
        if (observation.pm10() == null && observation.pm25() == null) {
            return UnavailableDto.of("AIR_VALUES_MISSING_OR_FLAGGED", false);
        }
        AirQuality saved = repository.findTop20ByForestIdAndIsSampleOrderByObservedAtDescIdDesc(forest.getId(), false)
                .stream().filter(row -> row.getObservedAt().equals(observation.observedAt())
                        && row.getStationName().equals(observation.stationName())
                        && AirQualityClient.SOURCE.equals(row.getSource())).findFirst().orElse(null);
        if (saved == null || !same(saved.getPm10(), observation.pm10()) || !same(saved.getPm25(), observation.pm25())) {
            return UnavailableDto.of("AIR_REVISION_CONFLICT", false);
        }
        return dto(saved);
    }

    private boolean same(BigDecimal left, BigDecimal right) {
        return left == null ? right == null : right != null && left.compareTo(right) == 0;
    }

    private AirObservationDto dto(AirQuality row) {
        return new AirObservationDto(row.getId().toString(), row.getForest().getId().toString(), row.getStationName(),
                row.getObservedAt(), row.getFetchedAt(), row.getPm10(), row.getPm25(), row.getSource(), row.getIsSample());
    }
}
