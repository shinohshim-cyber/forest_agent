package com.forestagent.service;

import com.forestagent.dto.MonitoringPreflightDto;
import com.forestagent.dto.MonitoringStatusDto;
import com.forestagent.config.MonitoringExecutionGate;
import com.forestagent.exception.ApiFailure;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/** Internal observation code is release-gated. No scheduler or public execution endpoint. */
@Service
@Profile("db")
public class MonitoringCoordinator {
    private final MonitoringTargetService targets;
    private final PlanEvaluationService evaluations;
    private final MonitoringTrial trial;
    private final MonitoringCycleLock lock = new MonitoringCycleLock();
    private volatile MonitoringStatusDto.Cycle lastCycle;
    private MonitoringPreflightDto.Cursor cursor;
    public MonitoringCoordinator(MonitoringTargetService targets) {
        this(targets, null, new MonitoringTrial(com.forestagent.config.MonitoringSettings.disabled(), java.time.Clock.systemUTC(), () -> false));
    }
    @org.springframework.beans.factory.annotation.Autowired
    public MonitoringCoordinator(MonitoringTargetService targets, PlanEvaluationService evaluations, MonitoringTrial trial) {
        this.targets = targets; this.evaluations = evaluations; this.trial = trial;
    }
    public MonitoringPreflightDto prepare(int limit, MonitoringPreflightDto.Cursor cursor) { return targets.inspect(limit, cursor); }
    public MonitoringStatusDto status() {
        var state = trial.snapshot();
        return new MonitoringStatusDto("R1_RELEASE_READY", trial.settings().enabled(), trial.allowed(),
                !trial.settings().enabled() ? "EXECUTION_APPROVAL_REQUIRED" : state.stopReason(),
                state.timerRegistered(), PlanEvaluationStore.AUTO_POLICY, lastCycle, state);
    }
    public String lastError() { return lastCycle == null ? null : lastCycle.errorCode(); }
    public void observeOnce(MonitoringBudget.Limits limits) {
        // Must stay first: disabled calls never select targets, change status, collect, or write.
        MonitoringExecutionGate.requireApproved();
        trial.checkActive();
        if (!limits.equals(trial.settings().cycle())) throw new IllegalArgumentException("Unapproved monitoring limits");
        if (evaluations == null) throw new IllegalStateException("Observation dependencies unavailable");
        try (var lease = lock.enter()) {
            var started = java.time.Instant.now(); var budget = new MonitoringBudget(limits, trial);
            var collection = new MonitoringCollection(limits.targets() * 2);
            int selected = 0, completed = 0, reused = 0, failed = 0, attempted = 0;
            String state = "RUNNING", errorCode = null;
            lastCycle = new MonitoringStatusDto.Cycle(started, null, state, 0, 0, 0, 0, 0, null);
            try {
                budget.check();
                var rows = targets.approved(limits.targets(), cursor, trial.settings().planIds());
                boolean hasMore = rows.size() > limits.targets();
                var selectedRows = rows.subList(0, Math.min(rows.size(), limits.targets())); selected = selectedRows.size();
                state = selected == 0 ? "EMPTY" : "COMPLETED";
                for (var target : selectedRows) {
                    var planBudget = budget.beginPlan(); attempted++;
                    cursor = new MonitoringPreflightDto.Cursor(target.startAt(), target.id());
                    try {
                        var result = evaluations.evaluateAutomatic(target.id(), target.version(), java.util.UUID.randomUUID().toString(), planBudget, collection);
                        completed++; if (result.path("reused").asBoolean()) reused++;
                    } catch (RuntimeException error) {
                        failed++;
                        errorCode = error instanceof ApiFailure f ? f.getCode() : error instanceof MonitoringBudget.Exhausted e ? e.code() : "MONITORING_FAILED";
                        state = "PARTIAL"; break; // No next target/cycle after an unreviewed failure.
                    }
                }
                if (attempted == selected && !hasMore) cursor = null;
                if (failed > 0 && state.equals("COMPLETED")) state = "PARTIAL";
            } catch (RuntimeException error) {
                state = "PARTIAL";
                errorCode = error instanceof ApiFailure f ? f.getCode() : error instanceof MonitoringBudget.Exhausted e ? e.code() : "MONITORING_FAILED";
            } finally {
                lastCycle = new MonitoringStatusDto.Cycle(started, java.time.Instant.now(), state, selected, completed, reused, failed, budget.httpAttempts(), errorCode);
            }
        }
    }
}
