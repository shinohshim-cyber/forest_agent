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
    private final MonitoringCycleLock lock = new MonitoringCycleLock();
    private volatile MonitoringStatusDto.Cycle lastCycle;
    private MonitoringPreflightDto.Cursor cursor;
    public MonitoringCoordinator(MonitoringTargetService targets) { this.targets = targets; this.evaluations = null; }
    @org.springframework.beans.factory.annotation.Autowired
    public MonitoringCoordinator(MonitoringTargetService targets, PlanEvaluationService evaluations) {
        this.targets = targets; this.evaluations = evaluations;
    }
    public MonitoringPreflightDto prepare(int limit, MonitoringPreflightDto.Cursor cursor) { return targets.inspect(limit, cursor); }
    public MonitoringStatusDto status() {
        return new MonitoringStatusDto("IMPLEMENTED_DISABLED", false, MonitoringExecutionGate.allowed(),
                "EXECUTION_APPROVAL_REQUIRED", false, PlanEvaluationStore.AUTO_POLICY, lastCycle);
    }
    public void observeOnce(MonitoringBudget.Limits limits) {
        // Must stay first: disabled calls never select targets, change status, collect, or write.
        MonitoringExecutionGate.requireApproved();
        if (evaluations == null) throw new IllegalStateException("Observation dependencies unavailable");
        try (var lease = lock.enter()) {
            var started = java.time.Instant.now(); var budget = new MonitoringBudget(limits);
            var collection = new MonitoringCollection(limits.targets() * 2);
            int selected = 0, completed = 0, reused = 0, failed = 0, attempted = 0;
            String state = "RUNNING", errorCode = null;
            lastCycle = new MonitoringStatusDto.Cycle(started, null, state, 0, 0, 0, 0, 0, null);
            try {
                var page = targets.inspect(limits.targets(), cursor); selected = page.returnedCount();
                state = selected == 0 ? "EMPTY" : "COMPLETED";
                for (var target : page.targets()) {
                    var planBudget = budget.beginPlan(); attempted++;
                    cursor = new MonitoringPreflightDto.Cursor(target.startAt(), target.id());
                    try {
                        var result = evaluations.evaluateAutomatic(target.id(), target.version(), java.util.UUID.randomUUID().toString(), planBudget, collection);
                        completed++; if (result.path("reused").asBoolean()) reused++;
                    } catch (RuntimeException error) {
                        failed++;
                        errorCode = error instanceof ApiFailure f ? f.getCode() : error instanceof MonitoringBudget.Exhausted e ? e.code() : "MONITORING_FAILED";
                        if (error instanceof MonitoringBudget.Exhausted || java.util.Set.of("EXTERNAL_RATE_LIMIT", "EXTERNAL_AUTH_ERROR").contains(errorCode)) {
                            state = "PARTIAL"; break;
                        }
                    }
                }
                if (attempted == selected && !page.hasMore()) cursor = null;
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
