package com.forestagent.repository;

import com.fasterxml.jackson.databind.*;
import com.forestagent.config.*;
import com.forestagent.dto.*;
import com.forestagent.service.PlanPolicy;
import com.forestagent.utils.ForecastTime;
import java.time.*;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Actual observations remain UNKNOWN; validates immutable references, never manufactures safety. */
@Repository
@Profile("db")
public class ActualEvaluationEvidence {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final ForestSources sources;
    private final ExternalApiProperties freshness;
    public ActualEvaluationEvidence(JdbcTemplate jdbc, ObjectMapper mapper, ForestSources sources, ExternalApiProperties freshness) {
        this.jdbc = jdbc; this.mapper = mapper; this.sources = sources; this.freshness = freshness;
    }
    public JsonNode stamp(PlanDto plan) {
        return mapper.valueToTree(jdbc.queryForMap("""
                SELECT (SELECT count(*) FROM weather_forecasts WHERE forest_id=? AND NOT is_sample) AS weather_count,
                (SELECT coalesce(max(id),0) FROM weather_forecasts WHERE forest_id=? AND NOT is_sample) AS weather_max_id,
                (SELECT count(*) FROM air_quality WHERE forest_id=? AND NOT is_sample) AS air_count,
                (SELECT coalesce(max(id),0) FROM air_quality WHERE forest_id=? AND NOT is_sample) AS air_max_id
                """, Long.parseLong(plan.forestId()), Long.parseLong(plan.forestId()), Long.parseLong(plan.forestId()), Long.parseLong(plan.forestId())));
    }
    public void current(PlanDto plan, List<AnalysisSlotDto> slots, JsonNode context) {
        if (plan.isSample()) throw stale();
        com.forestagent.service.ObservationTrialPolicy.isTrial(plan);
        jdbc.queryForMap("SELECT model_version FROM phytoncide_models WHERE model_version='research-2021-v1' FOR SHARE");
        var mapping = sources.forForest(Long.parseLong(plan.forestId()));
        Instant now = Instant.now();
        for (var slot : slots) {
            if (!(slot.weather() instanceof WeatherDto weather) || weather.isSample() || !weather.forestId().equals(plan.forestId())
                    || !weather.validAt().equals(slot.validAt()) || !"UNKNOWN".equals(slot.safetyStatus())
                    || mapping == null || !mapping.hasEvidence() || freshness.publicationDelay() == null || freshness.weatherMaxAge() == null
                    || !weather.issuedAt().equals(ForecastTime.latestIssue(now, freshness.publicationDelay()))
                    || Duration.between(weather.issuedAt(), now).compareTo(Duration.ofMinutes(freshness.weatherMaxAge())) > 0) throw stale();
            var rows = jdbc.query("""
                    SELECT w.* FROM weather_forecasts w WHERE w.id=? AND w.forest_id=? AND NOT w.is_sample
                    AND NOT EXISTS(SELECT 1 FROM weather_forecasts n WHERE n.forest_id=w.forest_id AND NOT n.is_sample
                      AND n.source=w.source AND n.valid_at=w.valid_at AND n.issued_at>w.issued_at)
                    """, (rs,i) -> new WeatherDto(rs.getString("id"), rs.getString("forest_id"), rs.getTimestamp("issued_at").toInstant(),
                    rs.getTimestamp("valid_at").toInstant(),rs.getTimestamp("fetched_at").toInstant(),rs.getBigDecimal("temperature_c"),
                    rs.getBigDecimal("humidity_pct"),rs.getBigDecimal("wind_mps"),rs.getBigDecimal("rain_mm"),rs.getBigDecimal("rain_probability_pct"),
                    rs.getString("source"),rs.getString("location_code"),rs.getBoolean("is_sample")), Long.parseLong(weather.id()),Long.parseLong(plan.forestId()));
            if (rows.size()!=1 || !same(mapper.valueToTree(weather),mapper.valueToTree(rows.getFirst()))
                    || !com.forestagent.client.WeatherClient.SOURCE.equals(weather.source())) throw stale();
            Long airId = null;
            if (slot.airObservation() instanceof AirObservationDto air) {
                if (air.isSample() || !air.forestId().equals(plan.forestId()) || !air.stationName().equals(mapping.stationName())
                        || freshness.airMaxAge()==null || air.observedAt().isAfter(now)
                        || Duration.between(air.observedAt(),now).compareTo(Duration.ofMinutes(freshness.airMaxAge()))>0) throw stale();
                airId=Long.parseLong(air.id());
                var observations=jdbc.query("""
                        SELECT a.* FROM air_quality a WHERE a.id=? AND a.forest_id=? AND NOT a.is_sample AND a.source=?
                        AND NOT EXISTS(SELECT 1 FROM air_quality n WHERE n.forest_id=a.forest_id AND NOT n.is_sample
                          AND n.station_name=a.station_name AND n.source=a.source AND n.observed_at>a.observed_at)
                        """, (rs,i)-> new AirObservationDto(rs.getString("id"),rs.getString("forest_id"),rs.getString("station_name"),
                        rs.getTimestamp("observed_at").toInstant(),rs.getTimestamp("fetched_at").toInstant(),rs.getBigDecimal("pm10"),rs.getBigDecimal("pm25"),
                        rs.getString("source"),rs.getBoolean("is_sample")),airId,Long.parseLong(plan.forestId()),com.forestagent.client.AirQualityClient.SOURCE);
                if (observations.size()!=1 || !same(mapper.valueToTree(air),mapper.valueToTree(observations.getFirst()))) throw stale();
            }
            var analyses=jdbc.queryForList("""
                    SELECT p.inputs::text AS phyto,v.inputs::text AS visit FROM phytoncide_indices p JOIN visit_scores v ON v.phytoncide_id=p.id
                    WHERE p.id=? AND v.id=? AND p.forest_id=? AND v.forest_id=p.forest_id AND NOT p.is_sample AND NOT v.is_sample
                    AND p.valid_at=? AND v.valid_at=p.valid_at AND p.weather_id=? AND v.weather_id=p.weather_id
                    AND v.air_quality_id IS NOT DISTINCT FROM cast(? AS bigint) AND p.model_version='research-2021-v1' AND v.model_version='visit-v1'
                    AND p.status='UNAVAILABLE' AND p.score IS NULL AND p.concentration_ng_sm3 IS NULL AND v.status='UNAVAILABLE' AND v.score IS NULL
                    """, Long.parseLong(slot.phytoncide().path("id").asText()),Long.parseLong(slot.visitScore().path("id").asText()),
                    Long.parseLong(plan.forestId()),slot.validAt().atOffset(ZoneOffset.UTC),Long.parseLong(weather.id()),airId);
            if (analyses.size()!=1) throw stale();
            try {
                var p=mapper.readTree(analyses.getFirst().get("phyto").toString()); var v=mapper.readTree(analyses.getFirst().get("visit").toString());
                if (!same(p.path("calculation"),slot.phytoncide().path("inputs")) || !same(p.path("weather"),mapper.valueToTree(weather))
                        || !same(p.path("modelRegistration"),context.path("model")) || !same(v.path("modelRegistration"),context.path("model"))
                        || !same(v.path("weather"),p.path("weather")) || !v.path("profile").equals(plan.preferences().path("profile"))
                        || !"UNKNOWN".equals(v.path("safetyStatus").asText()) || !v.path("airQualityForVisit").isNull()
                        || !same(p.path("airObservation"),mapper.valueToTree(slot.airObservation())) || !same(v.path("airObservation"),p.path("airObservation"))
                        || !same(p.path("request").path("speciesRatios"),context.path("forest").path("speciesRatios"))
                        || !p.path("request").path("speciesVersion").equals(context.path("forest").path("speciesVersion"))
                        || !p.path("environmentMappingVersion").equals(context.path("environmentMappingVersion"))
                        || !same(p.path("freshnessPolicy"),context.path("freshnessPolicy"))) throw stale();
            } catch (com.fasterxml.jackson.core.JsonProcessingException error) { throw stale(); }
        }
    }
    private boolean same(JsonNode a,JsonNode b) {
        if(a.isNumber()) return b.isNumber() && a.decimalValue().compareTo(b.decimalValue())==0;
        if(a.isObject()) { if(!b.isObject() || a.size()!=b.size()) return false; var f=a.fields(); while(f.hasNext()){var v=f.next();if(!same(v.getValue(),b.path(v.getKey())))return false;}return true; }
        return a.equals(b);
    }
    private RuntimeException stale() { return PlanPolicy.failure("PLAN_EVIDENCE_CHANGED","실제 관측·분석의 최신 근거가 변경되었거나 확인되지 않았습니다."); }
}
