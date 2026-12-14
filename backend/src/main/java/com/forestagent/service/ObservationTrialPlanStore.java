package com.forestagent.service;

import com.forestagent.config.ForestSources;
import com.forestagent.dto.*;
import com.forestagent.repository.PlanReadMapper;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Only instantiated by the non-web registration context. No external clients or scheduler. */
public class ObservationTrialPlanStore {
    private final JdbcTemplate jdbc;
    private final ForestSources sources;
    public ObservationTrialPlanStore(JdbcTemplate jdbc, ForestSources sources) { this.jdbc = jdbc; this.sources = sources; }
    private void serialize() {
        jdbc.execute("SELECT pg_advisory_xact_lock(706664810231804001)");
    }
    private void forest(long id) {
        if (jdbc.queryForObject("SELECT is_sample FROM forests WHERE id=? FOR UPDATE", Boolean.class, id)) throw ObservationTrialPolicy.invalid();
    }
    private void noProposals(String id) {
        if (jdbc.queryForObject("SELECT count(*) FROM plan_recommendations WHERE plan_id=?", Long.class, Long.parseLong(id)) != 0) throw ObservationTrialPolicy.invalid();
    }
    private List<PlanDto> trialRows() {
        return jdbc.query(PlanReadMapper.SELECT + " WHERE p.preferences->>'policyVersion'=? OR p.preferences->>'purpose'=? OR jsonb_exists(p.preferences,'trialReference') ORDER BY p.id",
                PlanReadMapper::read, ObservationTrialPolicy.VERSION, ObservationTrialPolicy.PURPOSE);
    }
    @Transactional(timeout = 10)
    public Map<String, Object> register(ObservationTrialCommand command) {
        serialize(); forest(command.forestId());
        var mapping = sources.forForest(command.forestId());
        if (mapping == null || !mapping.hasEvidence() || !"public-env-20261209-v1".equals(mapping.mappingVersion())
                || mapping.nx() == null || mapping.ny() == null || mapping.nx() < 1 || mapping.nx() > 149
                || mapping.ny() < 1 || mapping.ny() > 253 || mapping.stationName() == null || mapping.stationName().isBlank()) throw ObservationTrialPolicy.invalid();
        var model = jdbc.queryForMap("SELECT status FROM phytoncide_models WHERE model_version='research-2021-v1' FOR SHARE");
        if (!"DRAFT".equals(model.get("status")) || !command.startAt().isAfter(Instant.now())) throw ObservationTrialPolicy.invalid();
        var preferences = ObservationTrialPolicy.preferences(command);
        PlanDto reused = null;
        int active = 0;
        for (var plan : trialRows()) {
            if (!ObservationTrialPolicy.isTrial(plan)) throw ObservationTrialPolicy.invalid();
            noProposals(plan.id());
            if ("SCHEDULED".equals(plan.status())) active++;
            if (plan.preferences().path("trialReference").asText().equals(command.trialReference())) {
                if (reused != null || !plan.forestId().equals(Long.toString(command.forestId())) || !plan.startAt().equals(command.startAt())
                        || !plan.endAt().equals(command.endAt()) || !plan.preferences().equals(preferences) || !"SCHEDULED".equals(plan.status())) throw ObservationTrialPolicy.invalid();
                reused = plan;
            }
        }
        if (active > 1 || (reused == null && active != 0)) throw PlanPolicy.failure("TRIAL_ACTIVE_CONFLICT", "활성 관측 시험이 이미 존재합니다.");
        if (reused != null) return Map.of("reused", true, "plan", reused);
        if (jdbc.queryForObject("SELECT count(*) FROM visit_plans WHERE forest_id=? AND status='SCHEDULED' AND start_at=? AND end_at=?", Long.class,
                command.forestId(), command.startAt().atOffset(ZoneOffset.UTC), command.endAt().atOffset(ZoneOffset.UTC)) != 0) throw PlanPolicy.failure("PLAN_DUPLICATE", "동일 기간의 활성 일정이 존재합니다.");
        Long id = jdbc.queryForObject("""
                INSERT INTO visit_plans(forest_id,session_id,start_at,end_at,status,version,preferences,visit_score_id,last_evaluated_at,created_at,updated_at)
                VALUES(?,NULL,?,?,'SCHEDULED',0,CAST(? AS jsonb),NULL,NULL,now(),now()) RETURNING id
                """, Long.class, command.forestId(), command.startAt().atOffset(ZoneOffset.UTC), command.endAt().atOffset(ZoneOffset.UTC), preferences.toString());
        var result = read(id);
        if (!ObservationTrialPolicy.isTrial(result)) throw ObservationTrialPolicy.invalid();
        return Map.of("reused", false, "plan", result);
    }
    private PlanDto read(long id) {
        return jdbc.queryForObject(PlanReadMapper.SELECT + " WHERE p.id=?", PlanReadMapper::read, id);
    }
    @Transactional(timeout = 10)
    public PlanDto cancel(long id, long version, String reference) {
        serialize(); var before = read(id); forest(Long.parseLong(before.forestId()));
        var plan = jdbc.queryForObject(PlanReadMapper.SELECT + " WHERE p.id=? FOR UPDATE OF p", PlanReadMapper::read, id);
        if (!before.forestId().equals(plan.forestId()) || !ObservationTrialPolicy.isTrial(plan) || !reference.equals(plan.preferences().path("trialReference").asText())
                || !Long.toString(version).equals(plan.version())) throw ObservationTrialPolicy.invalid();
        noProposals(plan.id());
        if ("SCHEDULED".equals(plan.status())) jdbc.update("UPDATE visit_plans SET status='CANCELLED',version=version+1,updated_at=now() WHERE id=? AND version=?", id, version);
        return read(id);
    }
}
