package com.forestagent.service;

import com.forestagent.dto.*;
import com.forestagent.model.*;
import com.forestagent.repository.*;
import com.forestagent.utils.RequestValues;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("db")
public class PlanStore {
    private final VisitPlanRepository plans;
    private final ForestRepository forests;
    private final PlanEvidenceRepository evidence;
    private final JdbcTemplate jdbc;

    public PlanStore(VisitPlanRepository plans, ForestRepository forests, PlanEvidenceRepository evidence, JdbcTemplate jdbc) {
        this.plans = plans; this.forests = forests; this.evidence = evidence; this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PageDto<PlanDto> list(boolean sample, String status, int page, int size) {
        RequestValues.page(page, size);
        if (status != null && !Set.of("SCHEDULED", "CANCELLED", "COMPLETED").contains(status)) throw com.forestagent.exception.ApiFailure.badRequest();
        var rows = plans.search(sample, status, PageRequest.of(page, size, Sort.by("startAt").ascending().and(Sort.by("id").ascending())));
        return new PageDto<>(rows.getContent().stream().map(this::dto).toList(), page, size, rows.getTotalElements());
    }

    @Transactional(readOnly = true)
    public PlanDto detail(String id, boolean sample) { return dto(require(RequestValues.id(id), sample)); }

    @Transactional(timeout = 10)
    public PlanDto create(PlanCommand command, List<AnalysisSlotDto> slots) {
        Forest forest = lockForest(command.forestId(), command.isSample());
        PlanPolicy.writable(command);
        ChatSession session = evidence.origin(command, command.sessionId(), true);
        evidence.current(command, slots);
        duplicate(command, command.sessionId(), null);
        VisitPlan plan = plans.saveAndFlush(VisitPlan.create(forest, session, command.startAt().toInstant(), command.endAt().toInstant(), command.preferences()));
        return dto(plan);
    }

    @Transactional(timeout = 10)
    public PlanDto update(long id, PlanDto before, PlanCommand command, List<AnalysisSlotDto> slots) {
        lockForests(Long.parseLong(before.forestId()), command.forestId(), command.isSample());
        VisitPlan plan = plans.lock(id, command.isSample()).orElseThrow(PlanPolicy::missing);
        check(plan, command.expectedVersion(), before);
        ObservationTrialPolicy.ordinaryOnly(dto(plan));
        if (plan.getStatus() != PlanStatus.SCHEDULED) throw PlanPolicy.failure("PLAN_NOT_ACTIVE", "활성 일정만 수정할 수 있습니다.");
        PlanPolicy.writable(command);
        evidence.origin(command, plan.getSession() == null ? null : plan.getSession().getId(), false);
        evidence.current(command, slots);
        duplicate(command, plan.getSession() == null ? null : plan.getSession().getId(), id);
        plan.revise(lockForest(command.forestId(), command.isSample()), command.startAt().toInstant(), command.endAt().toInstant(), command.preferences());
        invalidate(id);
        plans.flush();
        return dto(plan);
    }

    @Transactional(timeout = 10)
    public void cancel(long id, boolean sample, long expectedVersion, PlanDto before) {
        lockForest(Long.parseLong(before.forestId()), sample);
        VisitPlan plan = plans.lock(id, sample).orElseThrow(PlanPolicy::missing);
        check(plan, expectedVersion, before);
        if (ObservationTrialPolicy.isTrial(dto(plan)) && jdbc.queryForObject("SELECT count(*) FROM plan_recommendations WHERE plan_id=?", Long.class, id) != 0)
            throw ObservationTrialPolicy.invalid();
        if (plan.getStatus() == PlanStatus.CANCELLED) return;
        if (plan.getStatus() != PlanStatus.SCHEDULED) throw PlanPolicy.failure("PLAN_NOT_ACTIVE", "완료된 일정은 취소할 수 없습니다.");
        plan.cancel();
        invalidate(id);
        plans.flush();
    }

    private void check(VisitPlan plan, long version, PlanDto before) {
        if (plan.getVersion() != version || !plan.getForest().getId().toString().equals(before.forestId()))
            throw PlanPolicy.failure("PLAN_VERSION_CONFLICT", "일정이 변경되었습니다. 최신 일정을 확인해주세요.");
    }
    private void duplicate(PlanCommand command, Long session, Long excluded) {
        if (plans.duplicates(command.forestId(), command.startAt().toInstant(), command.endAt().toInstant(), session,
                command.preferences().toString(), excluded) != 0) throw PlanPolicy.failure("PLAN_DUPLICATE", "같은 조건의 활성 일정이 이미 저장되어 있습니다.");
    }
    private void invalidate(long id) {
        jdbc.update("UPDATE plan_recommendations SET status='EXPIRED',decided_at=now() WHERE plan_id=? AND status='PENDING'", id);
    }
    private VisitPlan require(long id, boolean sample) { return plans.findByIdAndForestIsSample(id, sample).orElseThrow(PlanPolicy::missing); }
    private Forest lockForest(long id, boolean sample) {
        Forest row = forests.lock(id).orElseThrow(com.forestagent.exception.ApiFailure::notFound);
        if (row.getIsSample() != sample) throw com.forestagent.exception.ApiFailure.notFound();
        return row;
    }
    private void lockForests(long oldId, long newId, boolean sample) {
        for (long id : java.util.stream.LongStream.of(oldId, newId).distinct().sorted().toArray()) lockForest(id, sample);
    }
    private PlanDto dto(VisitPlan row) {
        PlanDto result = new PlanDto(row.getId().toString(), row.getForest().getId().toString(), row.getForest().getName(),
                row.getSession() == null ? null : row.getSession().getId().toString(), row.getStartAt(), row.getEndAt(), row.getStatus().name(),
                row.getVersion().toString(), row.getPreferences().deepCopy(), row.getVisitScore() == null ? null : row.getVisitScore().getId().toString(),
                row.getLastEvaluatedAt(), row.getCreatedAt(), row.getUpdatedAt(), row.getForest().getIsSample(),
                row.getPreferences().path("policyVersion").asText(null), "UNKNOWN");
        ObservationTrialPolicy.isTrial(result);
        return result;
    }
}
