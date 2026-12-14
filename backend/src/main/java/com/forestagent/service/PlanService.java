package com.forestagent.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.forestagent.dto.*;
import com.forestagent.utils.RequestValues;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("db")
public class PlanService {
    private final PlanStore store;
    private final ForestService forests;
    private final AnalysisService analyses;

    public PlanService(PlanStore store, ForestService forests, AnalysisService analyses) {
        this.store = store; this.forests = forests; this.analyses = analyses;
    }
    public PlanDto create(JsonNode body, String requestId) {
        PlanCommand command = PlanPolicy.command(body, false);
        forests.require(Long.toString(command.forestId()), command.isSample());
        PlanPolicy.writable(command);
        return store.create(command, verify(command, requestId));
    }
    public PlanDto update(String id, JsonNode body, String requestId) {
        PlanCommand command = PlanPolicy.command(body, true);
        PlanDto before = store.detail(id, command.isSample());
        ObservationTrialPolicy.ordinaryOnly(before);
        if (!before.version().equals(command.expectedVersion().toString())) throw PlanPolicy.failure("PLAN_VERSION_CONFLICT", "일정이 변경되었습니다. 최신 일정을 확인해주세요.");
        forests.require(Long.toString(command.forestId()), command.isSample());
        PlanPolicy.writable(command);
        return store.update(RequestValues.id(id), before, command, verify(command, requestId));
    }
    public void cancel(String id, boolean sample, String ifMatch) {
        long version = PlanPolicy.ifMatch(ifMatch);
        PlanDto before = store.detail(id, sample);
        store.cancel(RequestValues.id(id), sample, version, before);
    }
    private List<AnalysisSlotDto> verify(PlanCommand command, String requestId) {
        // Includes external HTTP and analysis-cache persistence. Never enclose this call in a plan transaction.
        Object result = analyses.forecast(Long.toString(command.forestId()), command.startAt(), command.endAt(),
                command.preferences().path("profile").asText(), command.isSample(), requestId);
        if (!(result instanceof List<?> rows) || rows.size() != Duration.between(command.startAt(), command.endAt()).toHours()) throw unavailable();
        List<AnalysisSlotDto> slots = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            if (!(rows.get(i) instanceof AnalysisSlotDto slot) || !slot.validAt().equals(command.startAt().toInstant().plusSeconds(i * 3600L))
                    || !slot.forestId().equals(Long.toString(command.forestId()))) throw unavailable();
            if ("UNSAFE".equals(slot.safetyStatus()) || "UNSAFE".equals(slot.visitScore().path("status").asText()))
                throw PlanPolicy.failure("PLAN_UNSAFE", "위험이 확인된 시간대는 저장할 수 없습니다.");
            if (!"UNKNOWN".equals(slot.safetyStatus()) || !"AVAILABLE".equals(slot.phytoncide().path("status").asText())
                    || !slot.phytoncide().path("isSample").asBoolean() || !slot.visitScore().path("isSample").asBoolean()
                    || !"UNAVAILABLE".equals(slot.visitScore().path("status").asText()) || !slot.visitScore().path("score").isNull()) throw unavailable();
            slots.add(slot);
        }
        return List.copyOf(slots);
    }
    private RuntimeException unavailable() { return PlanPolicy.failure("PLAN_ANALYSIS_UNAVAILABLE", "전체 방문 시간대의 샘플 근거가 제공되지 않습니다."); }
}
