package com.forestagent.repository;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.forestagent.dto.*;
import com.forestagent.model.*;
import com.forestagent.service.ForestService;
import com.forestagent.service.ModelService;
import com.forestagent.service.PlanPolicy;
import com.forestagent.utils.RequestValues;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("db")
public class PlanEvidenceRepository {
    private final EntityManager entities;
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final ForestService forests;
    private final ModelService models;

    public PlanEvidenceRepository(EntityManager entities, JdbcTemplate jdbc, ObjectMapper mapper,
            ForestService forests, ModelService models) {
        this.entities = entities; this.jdbc = jdbc; this.mapper = mapper; this.forests = forests; this.models = models;
    }

    public ChatSession origin(PlanCommand command, Long sessionId, boolean checkRecommendation) {
        if (sessionId == null) return null;
        ChatSession session = entities.find(ChatSession.class, sessionId, LockModeType.PESSIMISTIC_READ);
        if (session == null || session.getIsSample() != command.isSample()) throw PlanPolicy.failure("PLAN_REFERENCE_CONFLICT", "대화 참조 또는 데이터 모드가 다릅니다.");
        if (!checkRecommendation || command.recommendationMessageId() == null) return session;
        if (jdbc.queryForObject("SELECT count(*) FROM agent_execution_logs WHERE session_id=? AND status='RUNNING'", Long.class, sessionId) != 0)
            throw PlanPolicy.failure("SESSION_BUSY", "대화 처리가 진행 중이므로 저장 전에 응답을 확인해주세요.");
        ChatMessage message = entities.find(ChatMessage.class, command.recommendationMessageId(), LockModeType.PESSIMISTIC_READ);
        if (message == null || message.getRole() != MessageRole.ASSISTANT || !message.getSession().getId().equals(sessionId)
                || message.getMetadata() == null) throw reference();
        JsonNode metadata = message.getMetadata();
        if (!PlanPolicy.preferences(metadata.path("conditions"), false).equals(command.preferences())) throw reference();
        var latest = jdbc.queryForList("SELECT metadata::text AS metadata FROM chat_messages WHERE session_id=? AND role='ASSISTANT' AND metadata IS NOT NULL ORDER BY id DESC LIMIT 1", sessionId);
        try {
            if (latest.isEmpty() || !PlanPolicy.preferences(mapper.readTree(latest.getFirst().get("metadata").toString()).path("conditions"), false).equals(command.preferences())) throw reference();
        } catch (com.fasterxml.jackson.core.JsonProcessingException error) { throw reference(); }
        JsonNode chosen = null;
        for (JsonNode item : metadata.path("recommendations")) {
            if (item.path("rank").isIntegralNumber() && item.path("rank").intValue() == command.recommendationRank()) chosen = item;
        }
        if (chosen == null || !Long.toString(command.forestId()).equals(chosen.path("forestId").asText())
                || !sameInstant(chosen.path("startAt"), command.startAt().toInstant())
                || !sameInstant(chosen.path("endAt"), command.endAt().toInstant())
                || chosen.path("analysis").path("phytoncide").path("isSample").asBoolean(!command.isSample()) != command.isSample()) throw reference();
        return session;
    }

    public void current(PlanCommand command, List<AnalysisSlotDto> slots) {
        entities.find(PhytoncideModel.class, "research-2021-v1", LockModeType.PESSIMISTIC_READ);
        JsonNode model = mapper.valueToTree(models.get("research-2021-v1"));
        var detail = forests.detail(Long.toString(command.forestId()), command.isSample());
        for (AnalysisSlotDto slot : slots) {
            if (command.recommendationMessageId() != null) {
                var message = entities.find(ChatMessage.class, command.recommendationMessageId());
                JsonNode source = null;
                for (JsonNode item : message.getMetadata().path("recommendations")) if (item.path("rank").asInt() == command.recommendationRank()) source = item.path("analysis");
                if (source == null || !source.path("phytoncide").path("id").equals(slot.phytoncide().path("id"))
                        || !source.path("visitScore").path("id").equals(slot.visitScore().path("id"))) throw stale();
            }
            PhytoncideIndex phyto = entities.find(PhytoncideIndex.class, RequestValues.id(slot.phytoncide().path("id").asText()), LockModeType.PESSIMISTIC_READ);
            VisitScore visit = entities.find(VisitScore.class, RequestValues.id(slot.visitScore().path("id").asText()), LockModeType.PESSIMISTIC_READ);
            if (phyto == null || visit == null || !phyto.getForest().getId().equals(command.forestId())
                    || !visit.getForest().getId().equals(command.forestId()) || !phyto.getIsSample() || !visit.getIsSample()
                    || phyto.getStatus() != AnalysisStatus.AVAILABLE || visit.getStatus() != VisitStatus.UNAVAILABLE
                    || visit.getScore() != null || visit.getPhytoncide() == null || !visit.getPhytoncide().getId().equals(phyto.getId())
                    || visit.getWeather() == null || phyto.getWeather() == null || !visit.getWeather().getId().equals(phyto.getWeather().getId())
                    || !phyto.getValidAt().equals(slot.validAt()) || !visit.getValidAt().equals(slot.validAt())
                    || !Objects.equals(phyto.getSpeciesVersion(), detail.speciesVersion())
                    || !"visit-v1".equals(visit.getModelVersion()) || !"research-2021-v1".equals(phyto.getModel().getModelVersion())) throw stale();
            JsonNode input = phyto.getInputs();
            JsonNode requested = input.path("request");
            if (!sameJson(input.path("modelRegistration"), model)
                    || !sameJson(requested.path("speciesRatios"), mapper.valueToTree(detail.speciesRatios()))
                    || !Objects.equals(requested.path("speciesSourceUrl").asText(null), detail.speciesSourceUrl())
                    || !visit.getInputs().path("profile").equals(command.preferences().path("profile"))
                    || !visit.getInputs().path("phytoncideId").asText().equals(phyto.getId().toString())
                    || !sameJson(visit.getInputs().path("weather"), input.path("weather"))
                    || !sameJson(visit.getInputs().path("modelRegistration"), model)
                    || !"UNKNOWN".equals(visit.getInputs().path("safetyStatus").asText())
                    || !visit.getInputs().path("airQualityForVisit").isNull()) throw stale();
            if (!(slot.weather() instanceof WeatherDto weather) || phyto.getWeather() == null
                    || !weather.id().equals(phyto.getWeather().getId().toString())) throw stale();
            WeatherForecast row = entities.find(WeatherForecast.class, phyto.getWeather().getId(), LockModeType.PESSIMISTIC_READ);
            var current = new WeatherDto(row.getId().toString(), row.getForest().getId().toString(), row.getIssuedAt(), row.getValidAt(), row.getFetchedAt(),
                    row.getTemperatureC(), row.getHumidityPct(), row.getWindMps(), row.getRainMm(), row.getRainProbabilityPct(), row.getSource(), row.getLocationCode(), row.getIsSample());
            if (!sameJson(mapper.valueToTree(current), mapper.valueToTree(weather))
                    || !sameJson(input.path("weather"), mapper.valueToTree(weather)) || !row.getIsSample()
                    || !row.getForest().getId().equals(command.forestId()) || !row.getValidAt().equals(slot.validAt())) throw stale();
            // A newer issue for this slot invalidates a prepared write, even when older rows remain.
            if (jdbc.queryForObject("SELECT count(*) FROM weather_forecasts WHERE forest_id=? AND is_sample=? AND valid_at=? AND issued_at>?", Long.class,
                    command.forestId(), true, row.getValidAt().atOffset(java.time.ZoneOffset.UTC), row.getIssuedAt().atOffset(java.time.ZoneOffset.UTC)) != 0) throw stale();
            if (slot.airObservation() instanceof AirObservationDto air) {
                AirQuality observation = entities.find(AirQuality.class, RequestValues.id(air.id()), LockModeType.PESSIMISTIC_READ);
                if (observation == null || !observation.getIsSample() || !observation.getForest().getId().equals(command.forestId())) throw stale();
                var now = new AirObservationDto(observation.getId().toString(), observation.getForest().getId().toString(), observation.getStationName(),
                        observation.getObservedAt(), observation.getFetchedAt(), observation.getPm10(), observation.getPm25(), observation.getSource(), observation.getIsSample());
                if (!sameJson(mapper.valueToTree(now), mapper.valueToTree(air))) throw stale();
                if (visit.getAirQuality() == null || !visit.getAirQuality().getId().equals(observation.getId())
                        || !sameJson(visit.getInputs().path("airObservation"), mapper.valueToTree(air))
                        || jdbc.queryForObject("SELECT count(*) FROM air_quality WHERE forest_id=? AND is_sample=? AND observed_at>?", Long.class,
                                command.forestId(), true, observation.getObservedAt().atOffset(java.time.ZoneOffset.UTC)) != 0) throw stale();
            } else {
                if (visit.getAirQuality() != null) throw stale();
                if (jdbc.queryForObject("SELECT count(*) FROM air_quality WHERE forest_id=? AND is_sample=?", Long.class, command.forestId(), true) != 0) throw stale();
            }
        }
    }

    private boolean sameInstant(JsonNode text, Instant value) {
        try { return text.isTextual() && OffsetDateTime.parse(text.asText()).toInstant().equals(value); }
        catch (java.time.DateTimeException error) { return false; }
    }
    private boolean sameJson(JsonNode a, JsonNode b) {
        if (a.isNumber()) return b.isNumber() && a.decimalValue().compareTo(b.decimalValue()) == 0;
        if (a.isObject()) {
            if (!b.isObject() || a.size() != b.size()) return false;
            var fields = a.fields();
            while (fields.hasNext()) { var item = fields.next(); if (!sameJson(item.getValue(), b.path(item.getKey()))) return false; }
            return true;
        }
        return a.equals(b);
    }
    private RuntimeException reference() { return PlanPolicy.failure("PLAN_REFERENCE_CONFLICT", "저장된 추천의 대화·순위·장소·시간·최신 조건을 확인해주세요."); }
    private RuntimeException stale() { return PlanPolicy.failure("PLAN_EVIDENCE_CHANGED", "검증 중 근거가 변경되었습니다. 최신 자료를 조회한 뒤 다시 확인해주세요."); }
}
