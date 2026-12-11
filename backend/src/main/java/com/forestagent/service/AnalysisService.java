package com.forestagent.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.forestagent.client.AiAnalysisClient;
import com.forestagent.dto.*;
import com.forestagent.exception.ApiFailure;
import com.forestagent.utils.RequestValues;
import com.forestagent.config.ForestSources;
import com.forestagent.config.ExternalApiProperties;
import java.time.*;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Qualifier;
import java.util.concurrent.*;
import org.springframework.http.HttpStatus;

@Service
@Profile("db")
public class AnalysisService {
    private final ForestService forests;
    private final WeatherService weather;
    private final AirQualityService air;
    private final ModelService models;
    private final AiAnalysisClient ai;
    private final AnalysisStore store;
    private final ObjectMapper mapper;
    private final ExecutorService executor;
    private final ForestSources sources;
    private final ExternalApiProperties environmentPolicy;

    public AnalysisService(ForestService forests, WeatherService weather, AirQualityService air, ModelService models,
            AiAnalysisClient ai, AnalysisStore store, ObjectMapper mapper,
            @Qualifier("aiWorkExecutor") ExecutorService executor, ForestSources sources, ExternalApiProperties environmentPolicy) {
        this.forests = forests; this.weather = weather; this.air = air; this.models = models;
        this.ai = ai; this.store = store; this.mapper = mapper;
        this.executor = executor;
        this.sources = sources; this.environmentPolicy = environmentPolicy;
    }

    public Object forecast(String id, OffsetDateTime from, OffsetDateTime to, String profile, boolean sample, String requestId) {
        return forecast(id, from, to, profile, sample, requestId, null, null);
    }
    public Object forecast(String id, OffsetDateTime from, OffsetDateTime to, String profile, boolean sample, String requestId,
            MonitoringBudget.Plan monitoring, MonitoringCollection collection) {
        if (monitoring != null || collection != null) {
            com.forestagent.config.MonitoringExecutionGate.requireApproved();
            if (monitoring == null || collection == null || sample) throw new IllegalArgumentException("Invalid monitoring analysis");
        }
        RequestValues.period(from, to);
        validateProfile(profile);
        long allowance = monitoring == null ? Duration.ofSeconds(28).toNanos() : Math.min(Duration.ofSeconds(28).toNanos(), monitoring.workRemaining().toNanos());
        long deadline = System.nanoTime() + allowance;
        Future<Object> work = executor.submit(() -> forecastWithinDeadline(id, from, to, profile, sample, requestId, deadline, monitoring, collection));
        try { return work.get(allowance, TimeUnit.NANOSECONDS); }
        catch (TimeoutException error) {
            work.cancel(true);
            throw new ApiFailure(HttpStatus.GATEWAY_TIMEOUT, "ANALYSIS_DEADLINE_EXCEEDED", "분석 조회 시간이 초과되었습니다.");
        } catch (InterruptedException error) {
            work.cancel(true);
            Thread.currentThread().interrupt();
            throw new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "ANALYSIS_CANCELLED", "분석 요청이 취소되었습니다.");
        } catch (ExecutionException error) {
            if (error.getCause() instanceof RuntimeException failure) throw failure;
            throw AiAnalysisClient.invalid();
        }
    }

    private Object forecastWithinDeadline(String id, OffsetDateTime from, OffsetDateTime to, String profile,
            boolean sample, String requestId, long deadline, MonitoringBudget.Plan monitoring, MonitoringCollection collection) {
        var forest = forests.detail(id, sample);
        var model = models.get("research-2021-v1");
        Object forecast = weather.get(id, from, to, sample, monitoring, collection);
        checkDeadline(deadline);
        if (forecast instanceof UnavailableDto) return forecast;
        if (!(forecast instanceof List<?> rows)) throw AiAnalysisClient.invalid();
        Object observation = air.get(id, sample, monitoring, collection);
        checkDeadline(deadline);
        List<AnalysisSlotDto> slots = new ArrayList<>();
        for (Object row : rows) {
            if (!(row instanceof WeatherDto value)) throw AiAnalysisClient.invalid();
            slots.add(analyze(forest, model, value, observation, profile, sample, requestId, deadline, monitoring));
        }
        return slots;
    }

    public Object at(String id, OffsetDateTime at, String profile, boolean sample, String requestId) {
        Object result = forecast(id, at, at.plusSeconds(1), profile, sample, requestId);
        if (result instanceof List<?> rows) return rows.isEmpty() ? UnavailableDto.of("FORECAST_RANGE_UNAVAILABLE", sample) : rows.getFirst();
        return result;
    }

    private AnalysisSlotDto analyze(ForestDetailDto forest, ModelDto model, WeatherDto weather,
            Object observation, String profile, boolean sample, String requestId, long deadline, MonitoringBudget.Plan monitoring) {
        checkDeadline(deadline);
        if (monitoring != null) monitoring.checkWork();
        if (!weather.forestId().equals(forest.id()) || weather.isSample() != sample) throw AiAnalysisClient.invalid();
        ObjectNode input = mapper.createObjectNode();
        input.put("forestId", forest.id()); input.put("weatherId", weather.id());
        input.put("validAt", weather.validAt().toString()); input.put("issuedAt", weather.issuedAt().toString());
        input.set("temperatureC", mapper.valueToTree(weather.temperatureC())); input.set("humidityPct", mapper.valueToTree(weather.humidityPct()));
        input.set("speciesRatios", mapper.valueToTree(forest.speciesRatios()));
        input.set("speciesVersion", mapper.valueToTree(forest.speciesVersion()));
        input.set("speciesSourceUrl", mapper.valueToTree(forest.speciesSourceUrl()));
        input.put("modelVersion", model.modelVersion()); input.put("isSample", sample);
        JsonNode phyto = monitoring == null ? ai.post("phytoncide", input, requestId)
                : ai.post("phytoncide", input, requestId, Duration.ofNanos(deadline - System.nanoTime()));
        validateResult(phyto, sample, false);
        if (!model.modelVersion().equals(phyto.path("modelVersion").asText())
                || !model.status().equals(phyto.path("modelStatus").asText())
                || !phyto.path("inputs").path("forestId").equals(input.path("forestId"))
                || !phyto.path("inputs").path("weatherId").equals(input.path("weatherId"))
                || (!sample && "AVAILABLE".equals(phyto.path("status").asText()))) throw AiAnalysisClient.invalid();
        // Every submitted field must remain present and unchanged in the calculation provenance.
        var fields = input.fields();
        while (fields.hasNext()) {
            var entry = fields.next();
            JsonNode actual = phyto.path("inputs").path(entry.getKey());
            JsonNode expected = entry.getValue();
            if (!sameJson(expected, actual)) throw AiAnalysisClient.invalid();
        }
        ObjectNode visitInput = mapper.createObjectNode();
        visitInput.put("forestId", forest.id()); visitInput.put("validAt", weather.validAt().toString());
        visitInput.set("phytoncideResult", phyto); visitInput.set("weather", mapper.valueToTree(weather));
        visitInput.set("airObservation", observation instanceof AirObservationDto ? mapper.valueToTree(observation) : mapper.nullNode());
        visitInput.putNull("airQualityForVisit"); visitInput.put("safetyStatus", "UNKNOWN");
        visitInput.put("profile", profile); visitInput.put("policyVersion", "visit-v1"); visitInput.put("isSample", sample);
        if (monitoring != null) monitoring.checkWork();
        JsonNode visit = monitoring == null ? ai.post("visit-score", visitInput, requestId)
                : ai.post("visit-score", visitInput, requestId, Duration.ofNanos(deadline - System.nanoTime()));
        checkDeadline(deadline);
        validateResult(visit, sample, true);
        if (!"visit-v1".equals(visit.path("policyVersion").asText()) || !profile.equals(visit.path("profile").asText())
                || !"UNAVAILABLE".equals(visit.path("status").asText())) throw AiAnalysisClient.invalid();
        ObjectNode trusted = mapper.createObjectNode();
        trusted.set("request", input); trusted.set("modelRegistration", mapper.valueToTree(model));
        trusted.set("weather", mapper.valueToTree(weather)); trusted.set("airObservation", mapper.valueToTree(observation));
        trusted.put("safetyStatus", "UNKNOWN"); trusted.putNull("airQualityForVisit");
        var mapping = sources.forForest(RequestValues.id(forest.id()));
        trusted.put("environmentMappingVersion", mapping == null ? null : mapping.mappingVersion());
        // Explicit public policy fields only: never serialize ExternalApiProperties, which contains keys.
        var freshness = trusted.putObject("freshnessPolicy");
        freshness.put("publicationDelayMinutes", environmentPolicy.publicationDelay());
        freshness.put("weatherMaxAgeMinutes", environmentPolicy.weatherMaxAge());
        freshness.put("airMaxAgeMinutes", environmentPolicy.airMaxAge());
        trusted.set("calculation", phyto.path("inputs"));
        Long airId = observation instanceof AirObservationDto value ? RequestValues.id(value.id()) : null;
        if (monitoring != null) { monitoring.checkWork(); monitoring.reserveRows(MonitoringBudget.Rows.ANALYSIS, 2); }
        phyto = store.save(RequestValues.id(forest.id()), RequestValues.id(weather.id()), airId, weather.validAt(),
                forest.speciesVersion(), sample, phyto, visit, trusted);
        return new AnalysisSlotDto(forest.id(), weather.validAt(), weather, observation, phyto, visit, "UNKNOWN",
                List.of("FOREST_INTERIOR_REPRESENTATIVENESS_UNCONFIRMED", "SAFETY_AND_OPERATIONS_UNCONFIRMED", "NO_FUTURE_AIR_QUALITY"));
    }

    public static void validateProfile(String profile) {
        if (!Set.of("BALANCED", "PHYTONCIDE", "WEATHER", "AIR_QUALITY").contains(profile)) throw ApiFailure.badRequest();
    }

    private void checkDeadline(long deadline) {
        if (Thread.currentThread().isInterrupted() || System.nanoTime() >= deadline)
            throw new ApiFailure(HttpStatus.GATEWAY_TIMEOUT, "ANALYSIS_DEADLINE_EXCEEDED", "분석 조회 시간이 초과되었습니다.");
    }

    private boolean sameJson(JsonNode expected, JsonNode actual) {
        if (expected.isNumber()) return actual.isNumber() && expected.decimalValue().compareTo(actual.decimalValue()) == 0;
        if (expected.isObject()) {
            if (!actual.isObject() || expected.size() != actual.size()) return false;
            var fields = expected.fields();
            while (fields.hasNext()) {
                var entry = fields.next();
                if (!sameJson(entry.getValue(), actual.path(entry.getKey()))) return false;
            }
            return true;
        }
        return expected.equals(actual);
    }

    private void validateResult(JsonNode value, boolean sample, boolean visit) {
        String status = value.path("status").asText();
        if (!value.path("isSample").isBoolean() || value.path("isSample").asBoolean() != sample
                || !(visit ? Set.of("AVAILABLE", "UNAVAILABLE", "UNSAFE") : Set.of("AVAILABLE", "UNAVAILABLE")).contains(status)) throw AiAnalysisClient.invalid();
        JsonNode score = value.path("score");
        if ("AVAILABLE".equals(status)) {
            if (!score.isNumber() || score.decimalValue().signum() < 0 || score.decimalValue().compareTo(java.math.BigDecimal.valueOf(100)) > 0) throw AiAnalysisClient.invalid();
            if (!visit && (!value.path("concentrationNgSm3").isNumber() || value.path("concentrationNgSm3").decimalValue().signum() < 0)) throw AiAnalysisClient.invalid();
        } else if (!score.isNull() || !visit && !value.path("concentrationNgSm3").isNull()) throw AiAnalysisClient.invalid();
    }
}
