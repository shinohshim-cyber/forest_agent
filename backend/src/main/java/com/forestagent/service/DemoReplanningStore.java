package com.forestagent.service;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.forestagent.config.DemoReplanningConfig;
import com.forestagent.dto.*;
import com.forestagent.model.*;
import com.forestagent.repository.*;
import java.time.*;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("db")
public class DemoReplanningStore {
    private final ForestRepository forests;
    private final VisitPlanRepository plans;
    private final PlanRecommendationRepository proposals;
    private final PlanEvidenceRepository evidence;
    private final PlanEvaluationStore context;
    private final PlanStore planStore;
    private final DemoProposalEvidence metadata;
    private final JdbcTemplate jdbc;
    public DemoReplanningStore(ForestRepository forests, VisitPlanRepository plans, PlanRecommendationRepository proposals,
            PlanEvidenceRepository evidence, PlanEvaluationStore context, PlanStore planStore, DemoProposalEvidence metadata, JdbcTemplate jdbc) {
        this.forests = forests; this.plans = plans; this.proposals = proposals; this.evidence = evidence;
        this.context = context; this.planStore = planStore; this.metadata = metadata; this.jdbc = jdbc;
    }
    @Transactional(readOnly = true)
    public void precheck(PlanDto plan, long id) { pending(plan, proposals.findById(id).orElseThrow(DemoReplanningStore::missing)); }
    @Transactional(timeout = 5)
    public ProposalDto generate(DemoReplanningService.Prepared prepared, String requestId) {
        var plan = locked(prepared);
        var rows = proposals.findByPlanIdOrderByCreatedAtDescIdDesc(plan.getId());
        for (var row : rows) if (row.getBasePlanVersion().toString().equals(prepared.plan().version())
                && row.getEnvironmentVersion().equals(prepared.summary().path("environmentVersion").asText())) {
            pending(prepared.plan(), row); verifySummary(prepared, row); return dto(row);
        }
        if (rows.stream().anyMatch(r -> r.getStatus() == ProposalStatus.PENDING && r.getExpiresAt().isAfter(Instant.now())))
            throw PlanPolicy.failure("PROPOSAL_PENDING_CONFLICT", "이미 대기 중인 제안이 있습니다.");
        Instant now = Instant.now(); Instant expires = now.plusSeconds(21600);
        if (expires.isAfter(DemoReplanningConfig.ALTERNATIVE)) expires = DemoReplanningConfig.ALTERNATIVE;
        if (!expires.isAfter(now)) throw PlanPolicy.failure("PLAN_NOT_ACTIVE", "시연 방문 시간이 지났습니다.");
        Long id = jdbc.queryForObject("""
                INSERT INTO plan_recommendations(plan_id,base_plan_version,forest_id,start_at,end_at,environment_version,reason,created_at,expires_at)
                VALUES(?,?,900001,?,?,?,'[가상 시연] 12~13시 가상 운영 중단을 피해 11~12시로 변경 제안. 실제 안전 확인 아님.',?,?) RETURNING id
                """, Long.class, plan.getId(), plan.getVersion(), DemoReplanningConfig.ALTERNATIVE.atOffset(PlanPolicy.KST),
                DemoReplanningConfig.START.atOffset(PlanPolicy.KST), prepared.summary().path("environmentVersion").asText(), now.atOffset(PlanPolicy.KST), expires.atOffset(PlanPolicy.KST));
        jdbc.update("INSERT INTO notifications(recommendation_id,title,message) VALUES(?,'[가상 시연] 시간 변경 제안','서버 소유 가상 운영 시나리오입니다. 실제 안전 판정이 아니며 승인 전 일정은 유지됩니다.')", id);
        ObjectNode summary = prepared.summary().deepCopy(); summary.put("proposalId", id.toString());
        jdbc.update("""
                INSERT INTO agent_execution_logs(request_id,plan_id,execution_type,status,started_at,finished_at,tool_summary)
                VALUES(?,?,'REPLAN','SUCCESS',?,now(),cast(? AS jsonb))
                """, UUID.fromString(requestId), plan.getId(), prepared.started().atOffset(PlanPolicy.KST), summary.toString());
        return dto(proposals.findById(id).orElseThrow(DemoReplanningStore::missing));
    }
    @Transactional(timeout = 5)
    public PlanDto approve(DemoReplanningService.Prepared prepared, long proposalId) {
        var plan = locked(prepared);
        var proposal = proposals.lock(proposalId).orElseThrow(DemoReplanningStore::missing);
        pending(prepared.plan(), proposal); verifySummary(prepared, proposal);
        var command = prepared.target();
        if (plans.duplicates(900001L, DemoReplanningConfig.ALTERNATIVE, DemoReplanningConfig.START,
                plan.getSession() == null ? null : plan.getSession().getId(), command.preferences().toString(), plan.getId()) != 0)
            throw PlanPolicy.failure("PLAN_DUPLICATE", "같은 조건의 활성 일정이 있습니다.");
        proposal.approve();
        plan.revise(plan.getForest(), DemoReplanningConfig.ALTERNATIVE, DemoReplanningConfig.START, plan.getPreferences());
        plans.flush();
        jdbc.update("UPDATE plan_recommendations SET status='EXPIRED',decided_at=now() WHERE plan_id=? AND status='PENDING'", plan.getId());
        return planStore.detail(plan.getId().toString(), true);
    }
    private VisitPlan locked(DemoReplanningService.Prepared prepared) {
        forests.lock(900001L).orElseThrow(com.forestagent.exception.ApiFailure::notFound);
        var plan = plans.lock(Long.parseLong(prepared.plan().id()), true).orElseThrow(PlanPolicy::missing);
        if (!plan.getVersion().toString().equals(prepared.plan().version()) || !plan.getForest().getId().equals(900001L)
                || !plan.getStartAt().equals(DemoReplanningConfig.START) || !plan.getEndAt().equals(DemoReplanningConfig.END)
                || !plan.getPreferences().equals(prepared.plan().preferences())) throw PlanPolicy.failure("PLAN_VERSION_CONFLICT", "일정이 변경되었습니다.");
        if (plan.getStatus() != PlanStatus.SCHEDULED || !plan.getStartAt().isAfter(Instant.now())) throw PlanPolicy.failure("PLAN_NOT_ACTIVE", "미래 활성 일정만 시연할 수 있습니다.");
        if (!prepared.context().equals(context.context(prepared.plan()))) throw PlanPolicy.failure("PLAN_EVIDENCE_CHANGED", "평가 근거가 변경되었습니다.");
        PlanPolicy.writable(prepared.original()); PlanPolicy.writable(prepared.target());
        evidence.origin(prepared.original(), prepared.original().sessionId(), false);
        evidence.current(prepared.target(), prepared.slots());
        PlanEvaluationService.deadline(prepared.deadline());
        return plan;
    }
    private void verifySummary(DemoReplanningService.Prepared prepared, PlanRecommendation row) {
        var expected = prepared.summary().deepCopy(); expected.put("proposalId", row.getId().toString());
        var saved = metadata.find(row.getId().toString());
        if (!expected.equals(saved) || !row.getForest().getId().equals(900001L)
                || !row.getStartAt().equals(DemoReplanningConfig.ALTERNATIVE) || !row.getEndAt().equals(DemoReplanningConfig.START)
                || row.getOldScore() != null || row.getNewScore() != null
                || jdbc.queryForObject("SELECT count(*) FROM notifications WHERE recommendation_id=?", Integer.class, row.getId()) != 1)
            throw PlanPolicy.failure("PROPOSAL_EVIDENCE_CHANGED", "시연 제안의 최신 근거가 일치하지 않습니다.");
    }
    private void pending(PlanDto plan, PlanRecommendation row) {
        if (!row.getPlan().getId().toString().equals(plan.id()) || !row.getForest().getIsSample()) throw PlanPolicy.failure("PLAN_REFERENCE_CONFLICT", "제안의 일정/모드가 다릅니다.");
        if (!row.getBasePlanVersion().toString().equals(plan.version()) || row.getStatus() != ProposalStatus.PENDING || !row.getExpiresAt().isAfter(Instant.now()))
            throw PlanPolicy.failure("PROPOSAL_NOT_PENDING", "제안이 만료되었거나 처리됐습니다.");
    }
    private ProposalDto dto(PlanRecommendation row) {
        return metadata.decorate(new ProposalDto(row.getId().toString(), row.getPlan().getId().toString(), row.getBasePlanVersion().toString(),
                row.getForest().getId().toString(), row.getStartAt(), row.getEndAt(), null, null, row.getEnvironmentVersion(), row.getReason(),
                row.getStatus().name(), row.getCreatedAt(), row.getExpiresAt(), row.getDecidedAt(), true));
    }
    private static com.forestagent.exception.ApiFailure missing() {
        return new com.forestagent.exception.ApiFailure(org.springframework.http.HttpStatus.NOT_FOUND, "PROPOSAL_NOT_FOUND", "제안이 없습니다.");
    }
}
