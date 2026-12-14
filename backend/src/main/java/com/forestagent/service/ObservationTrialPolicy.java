package com.forestagent.service;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.forestagent.dto.*;
import com.forestagent.exception.ApiFailure;
import com.forestagent.utils.RequestValues;
import java.time.*;
import java.util.*;

/** An observation record is never a confirmed visit or an exception to ordinary creation. */
public final class ObservationTrialPolicy {
    public static final String VERSION = "plan-observation-trial-v1";
    public static final String PURPOSE = "OBSERVATION_TRIAL";
    public static final Set<String> KEYS = Set.of("departureArea", "startDate", "endDate", "transportType",
            "maxTravelMinutes", "preferredTime", "avoidRain", "profile", "policyVersion", "purpose",
            "trialReference", "acknowledgedUnconfirmed");
    private ObservationTrialPolicy() {}
    public static String reference(String value) {
        if (value == null || !value.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")) throw invalid();
        return UUID.fromString(value).toString();
    }
    private static String text(JsonNode node, String key) {
        if (!node.path(key).isTextual()) throw invalid(); return node.path(key).textValue();
    }
    public static ObservationTrialCommand command(JsonNode input, Clock clock) {
        exact(input, Set.of("forestId", "startAt", "endAt", "trialReference", "acknowledgeUnconfirmed"));
        if (!input.path("acknowledgeUnconfirmed").isBoolean() || !input.path("acknowledgeUnconfirmed").booleanValue()) throw invalid();
        try {
            long forest = RequestValues.id(text(input, "forestId"));
            Instant start = OffsetDateTime.parse(text(input, "startAt")).toInstant();
            Instant end = OffsetDateTime.parse(text(input, "endAt")).toInstant();
            period(start, end);
            if (!start.isAfter(clock.instant())) throw invalid();
            return new ObservationTrialCommand(forest, start, end, reference(text(input, "trialReference")));
        } catch (RuntimeException error) { throw invalid(); }
    }
    public static void period(Instant start, Instant end) {
        if (start == null || end == null || !Duration.between(start, end).equals(Duration.ofHours(1))
                || start.atOffset(PlanPolicy.KST).getMinute() != 0 || start.atOffset(PlanPolicy.KST).getSecond() != 0
                || start.getNano() != 0) throw invalid();
    }
    public static ObjectNode preferences(ObservationTrialCommand command) {
        period(command.startAt(), command.endAt());
        if (command.forestId() < 1) throw invalid();
        ObjectNode result = JsonNodeFactory.instance.objectNode();
        for (String key : KEYS) result.putNull(key);
        result.put("startDate", command.startAt().atOffset(PlanPolicy.KST).toLocalDate().toString());
        result.put("profile", "BALANCED"); result.put("policyVersion", VERSION); result.put("purpose", PURPOSE);
        result.put("trialReference", reference(command.trialReference())); result.put("acknowledgedUnconfirmed", true);
        return result;
    }
    public static void exact(JsonNode node, Set<String> keys) {
        if (node == null || !node.isObject() || node.size() != keys.size()) throw invalid();
        node.fieldNames().forEachRemaining(key -> { if (!keys.contains(key)) throw invalid(); });
    }
    public static boolean isTrial(PlanDto plan) {
        JsonNode prefs = plan.preferences();
        if (prefs == null || !prefs.isObject()) throw invalid();
        if (PlanPolicy.VERSION.equals(prefs.path("policyVersion").asText())) {
            PlanPolicy.preferences(prefs, true); return false;
        }
        if (!VERSION.equals(prefs.path("policyVersion").asText())) throw invalid();
        exact(prefs, KEYS);
        if (plan.isSample() || plan.sessionId() != null || plan.visitScoreId() != null || plan.lastEvaluatedAt() != null
                || !Set.of("SCHEDULED", "CANCELLED").contains(plan.status())
                || !VERSION.equals(plan.storagePolicyVersion()) || !"UNKNOWN".equals(plan.safetyStatus())) throw invalid();
        var expected = preferences(new ObservationTrialCommand(RequestValues.id(plan.forestId()), plan.startAt(), plan.endAt(), text(prefs, "trialReference")));
        if (!expected.equals(prefs)) throw invalid();
        return true;
    }
    public static void ordinaryOnly(PlanDto plan) {
        if (isTrial(plan)) throw PlanPolicy.failure("TRIAL_OPERATION_NOT_ALLOWED", "관측 시험 일정은 일반 수정·수동 평가·제안 처리 대상이 아닙니다.");
    }
    public static RuntimeException invalid() { return PlanPolicy.failure("TRIAL_POLICY_INVALID", "관측 시험 정책·목적·참조 또는 기간이 일치하지 않습니다."); }
}
