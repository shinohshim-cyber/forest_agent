package com.forestagent.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.forestagent.dto.ProposalDto;
import com.forestagent.exception.ApiFailure;
import com.forestagent.model.*;
import com.forestagent.repository.*;
import com.forestagent.utils.RequestValues;
import java.time.Instant;
import java.util.Set;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("db")
public class ProposalDecisionService {
    private final PlanStore planStore;
    private final DemoReplanningService demo;
    public Object approve(String id, JsonNode body, String requestId) {
        if (body != null && body.has("acknowledgeSyntheticScenario")) return demo.approve(id, body, requestId);
        PlanEvaluationService.fields(body, Set.of("proposalId", "expectedVersion", "isSample", "acknowledgeApproval"));
        if (!body.path("isSample").isBoolean() || !body.path("proposalId").isTextual()
                || !body.path("expectedVersion").isTextual() || !body.path("acknowledgeApproval").isBoolean()) throw ApiFailure.badRequest();
        long proposal = RequestValues.id(body.path("proposalId").asText());
        long version = PlanPolicy.version(body.path("expectedVersion").asText());
        if (!body.path("acknowledgeApproval").booleanValue())
            throw PlanPolicy.failure("APPROVAL_ACKNOWLEDGEMENT_REQUIRED", "제안 승인 요청을 명시적으로 확인해주세요.");
        var before = planStore.detail(id, body.path("isSample").booleanValue());
        ObservationTrialPolicy.ordinaryOnly(before);
        return transaction.execute(before, proposal, version, true);
    }
    public ProposalDto reject(String id, JsonNode body) {
        PlanEvaluationService.fields(body, Set.of("proposalId", "expectedVersion", "isSample"));
        if (!body.path("isSample").isBoolean() || !body.path("proposalId").isTextual() || !body.path("expectedVersion").isTextual()) throw ApiFailure.badRequest();
        long proposal = RequestValues.id(body.path("proposalId").asText());
        long version = PlanPolicy.version(body.path("expectedVersion").asText());
        var before = planStore.detail(id, body.path("isSample").booleanValue());
        ObservationTrialPolicy.ordinaryOnly(before);
        return rejectLocked(before, proposal, version);
    }
    // Called through the separate transactional delegate, not through a self-invoked @Transactional method.
    private ProposalDto rejectLocked(com.forestagent.dto.PlanDto before, long proposal, long version) {
        return transaction.execute(before, proposal, version, false);
    }
    private final RejectTransaction transaction;
    public ProposalDecisionService(PlanStore planStore, RejectTransaction transaction, DemoReplanningService demo) {
        this.planStore = planStore; this.transaction = transaction; this.demo = demo;
    }
    @Service
    @Profile("db")
    public static class RejectTransaction {
        private final ForestRepository forests;
        private final VisitPlanRepository plans;
        private final PlanRecommendationRepository proposals;
        private final DemoProposalEvidence metadata;
        public RejectTransaction(ForestRepository forests, VisitPlanRepository plans, PlanRecommendationRepository proposals, DemoProposalEvidence metadata) {
            this.forests = forests; this.plans = plans; this.proposals = proposals; this.metadata = metadata;
        }
        @Transactional(timeout = 5)
        public ProposalDto execute(com.forestagent.dto.PlanDto before, long proposalId, long version, boolean approval) {
            ObservationTrialPolicy.ordinaryOnly(before);
            forests.lock(Long.parseLong(before.forestId())).orElseThrow(ApiFailure::notFound);
            var plan = plans.lock(Long.parseLong(before.id()), before.isSample()).orElseThrow(PlanPolicy::missing);
            if (plan.getVersion() != version || !plan.getForest().getId().toString().equals(before.forestId())) throw PlanPolicy.failure("PLAN_VERSION_CONFLICT", "최신 일정 버전을 확인해주세요.");
            if (plan.getStatus() != PlanStatus.SCHEDULED || !plan.getStartAt().isAfter(Instant.now())) throw PlanPolicy.failure("PLAN_NOT_ACTIVE", "미래의 활성 일정만 제안을 결정할 수 있습니다.");
            var row = proposals.lock(proposalId).orElseThrow(() -> new ApiFailure(org.springframework.http.HttpStatus.NOT_FOUND, "PROPOSAL_NOT_FOUND", "제안이 없습니다."));
            if (!row.getPlan().getId().equals(plan.getId()) || row.getForest().getIsSample() != before.isSample()) throw PlanPolicy.failure("PLAN_REFERENCE_CONFLICT", "제안의 일정 또는 데이터 모드가 다릅니다.");
            if (row.getBasePlanVersion() != version || row.getStatus() != ProposalStatus.PENDING || !row.getExpiresAt().isAfter(Instant.now())) throw PlanPolicy.failure("PROPOSAL_NOT_PENDING", "제안이 만료되었거나 이미 처리됐습니다.");
            if (approval) throw PlanPolicy.failure("PROPOSAL_APPROVAL_UNAVAILABLE", "최신 위험·운영·대안 근거와 승인 정책이 준비되지 않아 일정을 변경할 수 없습니다.");
            row.reject(); proposals.flush();
            return metadata.decorate(new ProposalDto(row.getId().toString(), plan.getId().toString(), row.getBasePlanVersion().toString(), row.getForest().getId().toString(),
                    row.getStartAt(), row.getEndAt(), row.getOldScore() == null ? null : row.getOldScore().getId().toString(), row.getNewScore() == null ? null : row.getNewScore().getId().toString(),
                    row.getEnvironmentVersion(), row.getReason(), row.getStatus().name(), row.getCreatedAt(), row.getExpiresAt(), row.getDecidedAt(), before.isSample()));
        }
    }
}
