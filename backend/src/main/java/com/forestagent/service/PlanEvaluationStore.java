package com.forestagent.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.forestagent.dto.*;
import com.forestagent.config.ForestSources;
import com.forestagent.config.ExternalApiProperties;
import com.forestagent.model.*;
import com.forestagent.repository.*;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("db")
public class PlanEvaluationStore {
    public static final String POLICY = "monitor-observe-v1";
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final ForestRepository forests;
    private final VisitPlanRepository plans;
    private final PlanEvidenceRepository evidence;
    private final ForestService forestService;
    private final ModelService models;
    private final WeatherForecastRepository weather;
    private final ForestSources sources;
    private final ExternalApiProperties freshness;

    public PlanEvaluationStore(JdbcTemplate jdbc, ObjectMapper mapper, ForestRepository forests, VisitPlanRepository plans,
            PlanEvidenceRepository evidence, ForestService forestService, ModelService models, WeatherForecastRepository weather,
            ForestSources sources, ExternalApiProperties freshness) {
        this.jdbc = jdbc; this.mapper = mapper; this.forests = forests; this.plans = plans; this.evidence = evidence;
        this.forestService = forestService; this.models = models; this.weather = weather;
        this.sources = sources; this.freshness = freshness;
    }

    public JsonNode context(PlanDto plan) {
        ObjectNode value = mapper.createObjectNode();
        value.set("forest", mapper.valueToTree(forestService.detail(plan.forestId(), plan.isSample())));
        value.set("model", mapper.valueToTree(models.get("research-2021-v1")));
        value.set("preferences", plan.preferences());
        value.put("policyVersion", POLICY); value.put("visitPolicy", "visit-v1");
        var mapping = sources.forForest(Long.parseLong(plan.forestId()));
        value.put("environmentMappingVersion", mapping == null ? null : mapping.mappingVersion());
        var policy = value.putObject("freshnessPolicy");
        policy.put("publicationDelayMinutes", freshness.publicationDelay());
        policy.put("weatherMaxAgeMinutes", freshness.weatherMaxAge());
        policy.put("airMaxAgeMinutes", freshness.airMaxAge());
        return value;
    }

    @Transactional(timeout = 5)
    public JsonNode finish(PlanDto before, JsonNode context, List<AnalysisSlotDto> slots, ObjectNode summary,
            String requestId, Instant started, long deadline) {
        forests.lock(Long.parseLong(before.forestId())).orElseThrow(com.forestagent.exception.ApiFailure::notFound);
        VisitPlan row = plans.lock(Long.parseLong(before.id()), before.isSample()).orElseThrow(PlanPolicy::missing);
        current(row, before);
        if (!context.equals(context(before))) throw PlanPolicy.failure("PLAN_EVIDENCE_CHANGED", "평가 중 장소·모델·조건 근거가 변경되었습니다.");
        if (before.isSample()) {
            var data = weather.findByForestIdAndIsSampleAndValidAtGreaterThanEqualAndValidAtLessThanOrderByIssuedAtDescValidAtAsc(
                    Long.parseLong(before.forestId()), true, before.startAt(), before.endAt());
            Instant latest = data.isEmpty() ? null : data.getFirst().getIssuedAt();
            var ids = data.stream().filter(w -> w.getIssuedAt().equals(latest)).map(w -> w.getId().toString()).sorted().toList();
            var used = slots.stream().map(s -> ((WeatherDto) s.weather()).id()).sorted().toList();
            if (!ids.equals(used)) throw PlanPolicy.failure("PLAN_EVIDENCE_CHANGED", "평가 중 예보 제공 범위가 변경되었습니다.");
            var command = new PlanCommand(Long.parseLong(before.forestId()), before.startAt().atOffset(PlanPolicy.KST),
                    before.endAt().atOffset(PlanPolicy.KST), before.preferences(), true, true, null, null, null, Long.parseLong(before.version()));
            evidence.current(command, slots);
        }
        PlanEvaluationService.deadline(deadline);
        var found = completed(before, summary.path("environmentVersion").asText());
        if (!found.isEmpty()) return output(found.getFirst(), true);
        jdbc.update("""
                INSERT INTO agent_execution_logs(request_id,plan_id,execution_type,status,started_at,finished_at,tool_summary)
                VALUES(?,?,'EVALUATE','SUCCESS',?,now(),cast(? AS jsonb))
                """, UUID.fromString(requestId), Long.parseLong(before.id()), started.atOffset(PlanPolicy.KST), summary.toString());
        return output(completed(before, summary.path("environmentVersion").asText()).getFirst(), false);
    }

    @Transactional(timeout = 5)
    public void failure(PlanDto before, String requestId, Instant started, String code) {
        ObjectNode summary = mapper.createObjectNode();
        summary.put("planId", before.id());
        summary.put("policyVersion", POLICY); summary.put("planVersion", before.version()); summary.put("isSample", before.isSample());
        jdbc.update("""
                INSERT INTO agent_execution_logs(request_id,plan_id,execution_type,status,started_at,finished_at,error_code,tool_summary)
                VALUES(?,?,'EVALUATE','FAILED',?,now(),?,cast(? AS jsonb))
                """, UUID.fromString(requestId), Long.parseLong(before.id()), started.atOffset(PlanPolicy.KST), code, summary.toString());
    }

    @Transactional(readOnly = true)
    public JsonNode latest(PlanDto plan) {
        var rows = jdbc.queryForList("""
                SELECT id,request_id,status,error_code,finished_at,tool_summary::text AS summary FROM agent_execution_logs
                WHERE plan_id=? AND execution_type='EVALUATE' AND status IN ('SUCCESS','FAILED')
                AND tool_summary->>'policyVersion'=? AND tool_summary->>'planVersion'=? ORDER BY id DESC LIMIT 1
                """, Long.parseLong(plan.id()), POLICY, plan.version());
        if (!rows.isEmpty()) return output(rows.getFirst(), false);
        ObjectNode result = mapper.createObjectNode(); result.put("status", "NOT_EVALUATED"); result.put("planId", plan.id());
        result.put("planVersion", plan.version()); result.put("isSample", plan.isSample()); result.put("policyVersion", POLICY);
        return result;
    }

    private List<Map<String, Object>> completed(PlanDto plan, String environment) {
        return jdbc.queryForList("""
                SELECT id,request_id,status,error_code,finished_at,tool_summary::text AS summary FROM agent_execution_logs
                WHERE plan_id=? AND execution_type='EVALUATE' AND status='SUCCESS' AND tool_summary->>'policyVersion'=?
                AND tool_summary->>'planVersion'=? AND tool_summary->>'environmentVersion'=? ORDER BY id DESC LIMIT 1
                """, Long.parseLong(plan.id()), POLICY, plan.version(), environment);
    }
    private JsonNode output(Map<String, Object> row, boolean reused) {
        try {
            ObjectNode value = (ObjectNode) mapper.readTree(row.get("summary").toString());
            value.put("executionStatus", row.get("status").toString()); value.put("logId", row.get("id").toString());
            value.put("requestId", row.get("request_id").toString()); value.put("reused", reused);
            value.put("evaluatedAt", ((Timestamp) row.get("finished_at")).toInstant().toString());
            if (row.get("error_code") != null) { value.put("status", "FAILED"); value.put("reason", row.get("error_code").toString()); }
            return value;
        } catch (com.fasterxml.jackson.core.JsonProcessingException error) { throw new IllegalStateException("Invalid evaluation summary"); }
    }
    private void current(VisitPlan row, PlanDto before) {
        if (!row.getVersion().toString().equals(before.version()) || !row.getForest().getId().toString().equals(before.forestId()))
            throw PlanPolicy.failure("PLAN_VERSION_CONFLICT", "평가 중 일정이 변경되었습니다.");
        if (row.getStatus() != PlanStatus.SCHEDULED || !row.getStartAt().isAfter(Instant.now()))
            throw PlanPolicy.failure("PLAN_NOT_ACTIVE", "미래의 활성 일정만 평가할 수 있습니다.");
    }
}
