package com.forestagent.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.forestagent.client.AiAnalysisClient;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("db")
public class AnalysisStore {
    private final JdbcTemplate jdbc;
    private final ForestService forests;

    public AnalysisStore(JdbcTemplate jdbc, ForestService forests) { this.jdbc = jdbc; this.forests = forests; }

    @Transactional(timeout = 5)
    public JsonNode save(long forestId, Long weatherId, Long airId, Instant validAt, String speciesVersion,
            boolean sample, JsonNode phyto, JsonNode visit, JsonNode trustedInputs) {
        // Serialize analysis persistence for one forest; network calls have already completed.
        jdbc.queryForObject("SELECT id FROM forests WHERE id=? AND is_sample=? FOR UPDATE", Long.class, forestId, sample);
        jdbc.queryForMap("SELECT model_version FROM phytoncide_models WHERE model_version=? FOR SHARE", "research-2021-v1");
        var registration = trustedInputs.path("modelRegistration");
        if (jdbc.queryForObject("SELECT count(*) FROM phytoncide_models WHERE model_version=? AND status=? AND configuration=CAST(? AS jsonb) AND source_url=?",
                Integer.class, "research-2021-v1", registration.path("status").asText(), registration.path("configuration").toString(), registration.path("sourceUrl").asText()) != 1)
            throw AiAnalysisClient.invalid();
        var detail = forests.detail(Long.toString(forestId), sample);
        if (!java.util.Objects.equals(detail.speciesVersion(), speciesVersion)
                || !java.util.Objects.equals(detail.speciesSourceUrl(), trustedInputs.path("request").path("speciesSourceUrl").asText(null))) throw AiAnalysisClient.invalid();
        for (var entry : detail.speciesRatios().entrySet()) {
            var expected = trustedInputs.path("request").path("speciesRatios").path(entry.getKey());
            if (entry.getValue() == null ? !expected.isNull() : !expected.isNumber() || entry.getValue().compareTo(expected.decimalValue()) != 0)
                throw AiAnalysisClient.invalid();
        }
        if (!sample && "AVAILABLE".equals(phyto.path("status").asText())) throw AiAnalysisClient.invalid();
        // Recheck foreign keys/mode/timestamps at the write boundary; request-side checks are insufficient.
        if (weatherId != null && jdbc.queryForObject("SELECT count(*) FROM weather_forecasts WHERE id=? AND forest_id=? AND is_sample=? AND valid_at=?",
                Integer.class, weatherId, forestId, sample, validAt.atOffset(ZoneOffset.UTC)) != 1) throw AiAnalysisClient.invalid();
        var weather = trustedInputs.path("weather");
        if (weatherId != null && jdbc.queryForObject("""
                SELECT count(*) FROM weather_forecasts WHERE id=? AND issued_at=? AND source=? AND location_code=?
                AND temperature_c IS NOT DISTINCT FROM ? AND humidity_pct IS NOT DISTINCT FROM ?
                AND rain_probability_pct IS NOT DISTINCT FROM ? AND rain_mm IS NOT DISTINCT FROM ? AND wind_mps IS NOT DISTINCT FROM ?
                """, Integer.class, weatherId, Instant.parse(weather.path("issuedAt").asText()).atOffset(ZoneOffset.UTC),
                weather.path("source").asText(), weather.path("locationCode").asText(), decimal(weather, "temperatureC"),
                decimal(weather, "humidityPct"), decimal(weather, "rainProbabilityPct"), decimal(weather, "rainMm"), decimal(weather, "windMps")) != 1)
            throw AiAnalysisClient.invalid();
        if (airId != null && jdbc.queryForObject("SELECT count(*) FROM air_quality WHERE id=? AND forest_id=? AND is_sample=?",
                Integer.class, airId, forestId, sample) != 1) throw AiAnalysisClient.invalid();
        String inputs = trustedInputs.toString();
        var existing = jdbc.queryForList("SELECT id,inputs::text AS inputs FROM phytoncide_indices WHERE forest_id=? AND valid_at=? AND is_sample=? AND model_version=? AND inputs=CAST(? AS jsonb) AND status=? ORDER BY id DESC LIMIT 1",
                forestId, validAt.atOffset(ZoneOffset.UTC), sample, "research-2021-v1", inputs, phyto.path("status").asText());
        Long phytoId;
        if (!existing.isEmpty()) {
            phytoId = ((Number) existing.getFirst().get("id")).longValue();
        } else {
            // AVAILABLE uniqueness conflicts are never replaced by an older result with different inputs.
            if ("AVAILABLE".equals(phyto.path("status").asText()) && jdbc.queryForObject(
                    "SELECT count(*) FROM phytoncide_indices WHERE forest_id=? AND weather_id=? AND valid_at=? AND species_version=? AND model_version=? AND is_sample=? AND status='AVAILABLE'",
                    Integer.class, forestId, weatherId, validAt.atOffset(ZoneOffset.UTC), speciesVersion, "research-2021-v1", sample) > 0)
                throw new com.forestagent.exception.ApiFailure(org.springframework.http.HttpStatus.CONFLICT,
                        "ANALYSIS_INPUT_CONFLICT", "동일 버전의 분석 입력이 변경되어 재사용할 수 없습니다.");
            phytoId = jdbc.queryForObject("""
                    INSERT INTO phytoncide_indices(forest_id,weather_id,valid_at,concentration_ng_sm3,species_version,score,model_version,status,inputs,reason,is_sample)
                    VALUES(?,?,?,?,?,?,?, ?,CAST(? AS jsonb),?,?) RETURNING id
                    """, Long.class, forestId, weatherId, validAt.atOffset(ZoneOffset.UTC),
                    phyto.path("concentrationNgSm3").isNumber() ? phyto.path("concentrationNgSm3").decimalValue() : null,
                    speciesVersion, phyto.path("score").isNumber() ? phyto.path("score").decimalValue() : null,
                    "research-2021-v1", phyto.path("status").asText(), inputs, phyto.path("reason").isTextual() ? phyto.path("reason").asText() : null, sample);
        }
        ObjectNode result = phyto.deepCopy();
        result.put("id", phytoId.toString());
        result.put("calculatedAt", jdbc.queryForObject("SELECT calculated_at FROM phytoncide_indices WHERE id=?", java.sql.Timestamp.class, phytoId).toInstant().toString());
        // Visit inputs include profile and canonical environment/model request, not transient calculation timestamps.
        ObjectNode visitInputs = ((ObjectNode) trustedInputs).deepCopy();
        visitInputs.set("weights", visit.path("weights"));
        visitInputs.set("profile", visit.path("profile"));
        visitInputs.put("phytoncideId", phytoId.toString());
        String visitSnapshot = visitInputs.toString();
        var visits = jdbc.queryForList("SELECT id FROM visit_scores WHERE forest_id=? AND valid_at=? AND is_sample=? AND model_version=? AND inputs=CAST(? AS jsonb) AND status=? ORDER BY id DESC LIMIT 1",
                forestId, validAt.atOffset(ZoneOffset.UTC), sample, "visit-v1", visitSnapshot, visit.path("status").asText());
        Long visitId = visits.isEmpty() ? jdbc.queryForObject("""
                INSERT INTO visit_scores(forest_id,phytoncide_id,weather_id,air_quality_id,valid_at,score,model_version,status,inputs,reason,is_sample)
                VALUES(?,?,?,?,?,?,?, ?,CAST(? AS jsonb),?,?) RETURNING id
                """, Long.class, forestId, phytoId, weatherId, airId, validAt.atOffset(ZoneOffset.UTC),
                visit.path("score").isNumber() ? visit.path("score").decimalValue() : null,
                "visit-v1", visit.path("status").asText(), visitSnapshot, visit.path("reason").asText(null), sample)
                : ((Number) visits.getFirst().get("id")).longValue();
        ((ObjectNode) visit).put("id", visitId.toString());
        ((ObjectNode) visit).put("calculatedAt", jdbc.queryForObject("SELECT calculated_at FROM visit_scores WHERE id=?", java.sql.Timestamp.class, visitId).toInstant().toString());
        return result;
    }

    private java.math.BigDecimal decimal(JsonNode node, String key) {
        return node.path(key).isNumber() ? node.path(key).decimalValue() : null;
    }
}
