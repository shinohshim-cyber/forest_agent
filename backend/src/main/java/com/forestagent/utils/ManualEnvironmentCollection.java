package com.forestagent.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.core.json.JsonWriteFeature;
import com.forestagent.ForestAgentApplication;
import com.forestagent.config.ExternalApiProperties;
import com.forestagent.config.ForestSources;
import com.forestagent.dto.AirObservationDto;
import com.forestagent.dto.MonitoringStatusDto;
import com.forestagent.dto.UnavailableDto;
import com.forestagent.dto.WeatherDto;
import com.forestagent.exception.ApiFailure;
import com.forestagent.service.AirQualityService;
import com.forestagent.service.ForestService;
import com.forestagent.service.MonitoringCoordinator;
import com.forestagent.service.WeatherService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import javax.sql.DataSource;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

/** Explicit manual ID3 collection only. Never a web, scheduler, or Agent entry point. */
public final class ManualEnvironmentCollection {
    private static final ObjectMapper JSON = new ObjectMapper().findAndRegisterModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private static final ObjectWriter REPORT = JSON.writer().with(JsonWriteFeature.ESCAPE_NON_ASCII.mappedFeature());

    private ManualEnvironmentCollection() {}

    public static void main(String[] args) throws Exception {
        var report = new LinkedHashMap<String, Object>();
        report.put("forestId", "3");
        report.put("isSample", false);
        report.put("databaseAccessAttempted", false);
        report.put("weatherServiceCalls", 0);
        report.put("airServiceCalls", 0);
        report.put("httpAttemptsUpperBound", 44);
        report.put("actualHttpAttemptsMeasured", false);
        if (args.length == 0 || (args.length == 1 && "--preview".equals(args[0]))) {
            report.put("status", "NOT_EXECUTED");
            emit(report);
            return;
        }
        if (args.length != 1 || !Set.of("--collect-id3", "--inspect-id3").contains(args[0])) {
            report.put("status", "ARGUMENT_REJECTED");
            emit(report);
            System.exit(2);
        }
        boolean collect = "--collect-id3".equals(args[0]);
        report.put("mode", collect ? "COLLECT_ID3" : "INSPECT_ID3_READ_ONLY");
        report.put("status", "STOPPED");
        ConfigurableApplicationContext context = null;
        JdbcTemplate jdbc = null;
        Snapshot before = null;
        try {
            require("svc.sel3.cloudtype.app".equals(System.getenv("DB_HOST"))
                    && "31579".equals(System.getenv("DB_PORT"))
                    && "forest_agent".equals(System.getenv("DB_NAME")), "TARGET_REJECTED");
            require(Set.of("require", "verify-ca", "verify-full", "disable").contains(
                    Objects.toString(System.getenv("DB_SSL_MODE"), "")), "SSL_MODE_REQUIRED");
            for (String name : List.of("DB_USERNAME", "DB_PASSWORD", "INTERNAL_API_TOKEN")) {
                require(!Objects.toString(System.getenv(name), "").isBlank(), "CONFIGURATION_REQUIRED");
            }
            if (collect) {
                require("10".equals(System.getenv("WEATHER_PUBLICATION_DELAY_MINUTES"))
                        && "240".equals(System.getenv("WEATHER_MAX_AGE_MINUTES"))
                        && "120".equals(System.getenv("AIR_MAX_AGE_MINUTES")), "POLICY_MISMATCH");
                require(!Objects.toString(System.getenv("KMA_API_KEY"), "").isBlank()
                        && !Objects.toString(System.getenv("AIRKOREA_API_KEY"), "").isBlank(), "PROVIDER_KEYS_REQUIRED");
            }
            report.put("databaseAccessAttempted", true);
            context = new SpringApplicationBuilder(ForestAgentApplication.class).web(WebApplicationType.NONE).run(
                    "--spring.profiles.active=db", "--spring.main.web-application-type=none",
                    "--spring.jpa.hibernate.ddl-auto=validate", "--spring.sql.init.mode=never",
                    "--spring.datasource.hikari.connection-timeout=5000",
                    "--spring.datasource.hikari.data-source-properties.connectTimeout=5",
                    "--spring.datasource.hikari.data-source-properties.socketTimeout=10",
                    "--forest.monitor.enabled=false", "--forest.monitor.proposals-enabled=false",
                    "--forest.replan-demo.enabled=false", "--logging.level.root=OFF", "--spring.main.banner-mode=off");
            jdbc = new JdbcTemplate(context.getBean(DataSource.class));
            jdbc.setQueryTimeout(5);
            require("forest_agent".equals(jdbc.queryForObject("SELECT current_database()", String.class)), "TARGET_REJECTED");
            var forest = context.getBean(ForestService.class).detail("3", false);
            require(!forest.isSample() && Math.abs(forest.latitude() - 37.260598) < 0.0000001
                    && Math.abs(forest.longitude() - 126.932081) < 0.0000001, "FOREST_MISMATCH");
            var mapping = context.getBean(ForestSources.class).forForest(3L);
            require(mapping != null && Integer.valueOf(59).equals(mapping.nx()) && Integer.valueOf(120).equals(mapping.ny())
                    && "호매실".equals(mapping.stationName()) && mapping.hasEvidence()
                    && "public-env-20261215-chilbo-v1".equals(mapping.mappingVersion()), "MAPPING_MISMATCH");
            report.put("mapping", Map.of("nx", mapping.nx(), "ny", mapping.ny(),
                    "stationName", mapping.stationName(), "mappingVersion", mapping.mappingVersion()));
            report.put("initialMonitoring", monitoring(context));
            before = snapshot(jdbc);
            report.put("before", before.summary());
            if (!collect) {
                report.put("status", "INSPECTED_READ_ONLY");
            } else {
                System.out.println("MANUAL_COLLECTION_PROGRESS " + REPORT.writeValueAsString(report));
                OffsetDateTime from = Instant.now().atZone(ForecastTime.KST).toOffsetDateTime().truncatedTo(ChronoUnit.HOURS);
                OffsetDateTime to = from.plusHours(3);
                report.put("from", from);
                report.put("to", to);
                var weather = context.getBean(WeatherService.class);
                var air = context.getBean(AirQualityService.class);
                report.put("stage", "FIRST_WEATHER");
                report.put("weatherServiceCalls", 1);
                var firstWeather = weather(weather.get("3", from, to, false));
                report.put("weather", Map.of("issuedAt", firstWeather.getFirst().issuedAt(),
                        "returnedSlots", firstWeather.size(), "source", firstWeather.getFirst().source(),
                        "locationCode", firstWeather.getFirst().locationCode()));
                report.put("afterWeather", snapshot(jdbc).summary());
                report.put("stage", "FIRST_AIR");
                report.put("airServiceCalls", 1);
                var firstAir = air(air.get("3", false));
                report.put("air", airSummary(firstAir));
                Snapshot initial = snapshot(jdbc);
                report.put("afterInitial", initial.summary());
                report.put("initialPreviousRowsPreserved", initial.preserves(before));
                require(initial.preserves(before), "PREVIOUS_ROWS_CHANGED");
                boolean weatherVerified = false;
                if (ForecastTime.latestIssue(Instant.now(), 10).equals(firstWeather.getFirst().issuedAt())) {
                    report.put("stage", "DUPLICATE_WEATHER");
                    report.put("weatherServiceCalls", 2);
                    var repeatedWeather = weather(weather.get("3", from, to, false));
                    if (repeatedWeather.getFirst().issuedAt().equals(firstWeather.getFirst().issuedAt())) {
                        weatherVerified = snapshot(jdbc).weather().equals(initial.weather());
                        require(weatherVerified, "DUPLICATE_WEATHER_CHANGED");
                        report.put("weatherDuplicate", "SAME_ROWS_AND_IDS");
                    } else {
                        report.put("weatherDuplicate", "ISSUE_CHANGED_DURING_REQUEST");
                    }
                } else {
                    report.put("weatherDuplicate", "SKIPPED_ISSUE_CHANGED");
                }
                report.put("stage", "DUPLICATE_AIR");
                report.put("airServiceCalls", 2);
                var repeatedAir = air(air.get("3", false));
                Snapshot repeated = snapshot(jdbc);
                boolean airVerified = false;
                if (firstAir.observedAt().equals(repeatedAir.observedAt())) {
                    airVerified = repeated.air().equals(initial.air());
                    require(airVerified, "DUPLICATE_AIR_CHANGED");
                    report.put("airDuplicate", "SAME_ROWS_AND_IDS");
                } else {
                    report.put("airDuplicate", "NEW_OBSERVATION_NOT_DUPLICATE");
                    report.put("repeatedAir", airSummary(repeatedAir));
                }
                report.put("status", weatherVerified && airVerified ? "COLLECTED_DUPLICATES_VERIFIED" : "COLLECTED_DUPLICATE_INCOMPLETE");
                report.put("stage", "COMPLETE");
            }
        } catch (Exception error) {
            report.put("status", "STOPPED");
            report.put("errorClass", error.getClass().getSimpleName());
            if (error instanceof ApiFailure failure) report.put("errorCode", failure.getCode());
            if (error instanceof CollectionStop stop) report.put("reason", stop.code);
            if (error instanceof com.forestagent.client.ExternalJsonClient.AuthenticationFailure failure) {
                report.put("providerReason", failure.providerReason());
                report.put("upstreamStatus", failure.upstreamStatus());
            }
        } finally {
            if (jdbc != null) {
                try {
                    Snapshot after = snapshot(jdbc);
                    report.put("after", after.summary());
                    report.put("storedEvidence", Map.of(
                            "weather", evidence(jdbc, "SELECT id,issued_at,valid_at,fetched_at,source,location_code FROM weather_forecasts WHERE forest_id=3 AND is_sample=false ORDER BY issued_at DESC,valid_at LIMIT 1"),
                            "air", evidence(jdbc, "SELECT id,station_name,observed_at,fetched_at,source FROM air_quality WHERE forest_id=3 AND is_sample=false ORDER BY observed_at DESC,id DESC LIMIT 1")));
                    if (before != null) {
                        report.put("newWeatherRows", after.weather().size() - before.weather().size());
                        report.put("newAirRows", after.air().size() - before.air().size());
                        report.put("previousRowsPreserved", after.preserves(before));
                        if (!after.preserves(before)) report.put("status", "SNAPSHOT_CHANGE_REQUIRES_REVIEW");
                    }
                } catch (Exception error) { report.put("postRead", "UNCONFIRMED"); report.put("status", "POST_READ_UNCONFIRMED"); }
            }
            if (context != null) {
                try { report.put("finalMonitoring", monitoring(context)); }
                catch (Exception error) { report.put("status", "MONITORING_STATE_UNCONFIRMED"); }
                context.close();
                report.put("contextClosed", true);
            }
        }
        emit(report);
        if (!Set.of("INSPECTED_READ_ONLY", "COLLECTED_DUPLICATES_VERIFIED", "COLLECTED_DUPLICATE_INCOMPLETE").contains(report.get("status"))) System.exit(1);
    }

    private static MonitoringStatusDto monitoring(ConfigurableApplicationContext context) {
        var status = context.getBean(MonitoringCoordinator.class).status();
        var trial = status.trial();
        require(!status.enabled() && !status.executionAllowed() && !status.timerRegistered() && trial != null
                && "DISABLED".equals(trial.state()) && !trial.active() && trial.cyclesStarted() == 0
                && trial.httpAttempts() == 0 && trial.snapshotRowsReserved() == 0
                && trial.analysisRowsReserved() == 0 && trial.logRowsReserved() == 0, "MONITORING_NOT_DISABLED");
        return status;
    }

    private static List<WeatherDto> weather(Object value) {
        if (value instanceof UnavailableDto missing) throw new CollectionStop(missing.reason());
        require(value instanceof List<?> && !((List<?>) value).isEmpty(), "WEATHER_RESPONSE_INVALID");
        var result = ((List<?>) value).stream().map(row -> {
            require(row instanceof WeatherDto, "WEATHER_RESPONSE_INVALID");
            var slot = (WeatherDto) row;
            require("3".equals(slot.forestId()) && !slot.isSample() && "59,120".equals(slot.locationCode())
                    && "KMA_VILAGE_FCST".equals(slot.source()), "WEATHER_RESPONSE_MISMATCH");
            return slot;
        }).toList();
        return result;
    }

    private static AirObservationDto air(Object value) {
        if (value instanceof UnavailableDto missing) throw new CollectionStop(missing.reason());
        require(value instanceof AirObservationDto, "AIR_RESPONSE_INVALID");
        var observation = (AirObservationDto) value;
        require("3".equals(observation.forestId()) && !observation.isSample() && "호매실".equals(observation.stationName())
                && "AIRKOREA_STATION".equals(observation.source()), "AIR_RESPONSE_MISMATCH");
        return observation;
    }

    private static Map<String, Object> airSummary(AirObservationDto value) {
        return Map.of("observedAt", value.observedAt(), "stationName", value.stationName(), "source", value.source(),
                "pm10Available", value.pm10() != null, "pm25Available", value.pm25() != null);
    }

    private record Snapshot(Map<String, String> weather, Map<String, String> air) {
        Map<String, Object> summary() { return Map.of("weatherRows", weather.size(), "airRows", air.size(),
                "weatherSha256", digest(weather.toString()), "airSha256", digest(air.toString())); }
        boolean preserves(Snapshot previous) { return weather.entrySet().containsAll(previous.weather.entrySet())
                && air.entrySet().containsAll(previous.air.entrySet()); }
    }

    private static Snapshot snapshot(JdbcTemplate jdbc) throws Exception {
        return new Snapshot(rows(jdbc, "SELECT id,source,issued_at,valid_at,fetched_at,temperature_c,humidity_pct,wind_mps,rain_mm,rain_probability_pct,location_code FROM weather_forecasts WHERE forest_id=3 AND is_sample=false ORDER BY id"),
                rows(jdbc, "SELECT id,station_name,observed_at,fetched_at,pm10,pm25,source FROM air_quality WHERE forest_id=3 AND is_sample=false ORDER BY id"));
    }

    private static Map<String, String> rows(JdbcTemplate jdbc, String sql) throws Exception {
        var result = new TreeMap<String, String>();
        for (var row : jdbc.queryForList(sql)) {
            var normalized = new TreeMap<String, Object>();
            row.forEach((key, value) -> normalized.put(key, value instanceof Timestamp time ? time.toInstant().toString() : value));
            result.put(row.get("id").toString(), digest(JSON.writeValueAsString(normalized)));
        }
        return result;
    }

    private static List<Map<String, Object>> evidence(JdbcTemplate jdbc, String sql) {
        return jdbc.queryForList(sql).stream().map(row -> {
            Map<String, Object> result = new LinkedHashMap<>();
            row.forEach((key, value) -> result.put(key, value instanceof Timestamp time ? time.toInstant().toString() : value));
            return result;
        }).toList();
    }

    private static String digest(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception error) { throw new IllegalStateException("HASH_FAILED"); }
    }

    private static void require(boolean condition, String code) { if (!condition) throw new CollectionStop(code); }
    private static final class CollectionStop extends RuntimeException {
        private final String code;
        private CollectionStop(String code) { this.code = code; }
    }
    private static void emit(Map<String, Object> report) throws Exception {
        System.out.println("MANUAL_COLLECTION_REPORT " + REPORT.writeValueAsString(report));
    }
}
