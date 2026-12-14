package com.forestagent.service;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.forestagent.client.AiAnalysisClient;
import com.forestagent.dto.*;
import com.forestagent.exception.ApiFailure;
import java.time.*;
import java.security.MessageDigest;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@Profile("db")
public class PlanEvaluationService {
    private final PlanStore plans;
    private final PlanEvaluationStore store;
    private final AnalysisService analysis;
    private final AiAnalysisClient ai;
    private final ObjectMapper mapper;
    public PlanEvaluationService(PlanStore plans, PlanEvaluationStore store, AnalysisService analysis, AiAnalysisClient ai, ObjectMapper mapper) {
        this.plans = plans; this.store = store; this.analysis = analysis; this.ai = ai; this.mapper = mapper;
    }
    public JsonNode latest(String id, boolean sample) { return store.latest(plans.detail(id, sample)); }
    public JsonNode latest(String id, boolean sample, String source) {
        if (!Set.of("manual", "automatic").contains(source)) throw ApiFailure.badRequest();
        var plan = plans.detail(id, sample);
        return source.equals("automatic") ? store.latestAutomatic(plan) : store.latest(plan);
    }
    public JsonNode evaluateAutomatic(String id, String version, String requestId, MonitoringBudget.Plan budget, MonitoringCollection collection) {
        com.forestagent.config.MonitoringExecutionGate.requireApproved();
        if (budget == null || collection == null) throw new IllegalArgumentException("Automatic budget required");
        budget.checkWork();
        var plan = plans.detail(id, false);
        ObservationTrialPolicy.isTrial(plan);
        if (!plan.version().equals(Long.toString(PlanPolicy.version(version)))) throw PlanPolicy.failure("PLAN_VERSION_CONFLICT", "일정이 변경되었습니다.");
        if (!"SCHEDULED".equals(plan.status()) || !plan.startAt().isAfter(Instant.now())) throw PlanPolicy.failure("PLAN_NOT_ACTIVE", "미래 활성 실제 일정만 관측할 수 있습니다.");
        return evaluateServer(plan, requestId, budget, collection);
    }
    public JsonNode evaluate(String id, JsonNode body, String requestId) {
        fields(body, Set.of("isSample", "expectedVersion", "acknowledgeSampleEvaluation"));
        if (!body.path("isSample").isBoolean() || !body.path("expectedVersion").isTextual()
                || !body.path("acknowledgeSampleEvaluation").isBoolean()) throw ApiFailure.badRequest();
        long version = PlanPolicy.version(body.path("expectedVersion").asText());
        PlanDto plan = plans.detail(id, body.path("isSample").booleanValue());
        ObservationTrialPolicy.ordinaryOnly(plan);
        if (!plan.version().equals(Long.toString(version))) throw PlanPolicy.failure("PLAN_VERSION_CONFLICT", "최신 일정 버전을 확인해주세요.");
        if (!"SCHEDULED".equals(plan.status()) || !plan.startAt().isAfter(Instant.now())) throw PlanPolicy.failure("PLAN_NOT_ACTIVE", "미래의 활성 일정만 평가할 수 있습니다.");
        if (plan.isSample() && !body.path("acknowledgeSampleEvaluation").booleanValue()) throw PlanPolicy.failure("SAMPLE_ACKNOWLEDGEMENT_REQUIRED", "가상 샘플 수동 평가에 동의해주세요.");
        return evaluateServer(plan, requestId, null, null);
    }
    private JsonNode evaluateServer(PlanDto plan, String requestId, MonitoringBudget.Plan budget, MonitoringCollection collection) {
        Instant started = Instant.now(); long end = budget == null ? System.nanoTime() + Duration.ofSeconds(35).toNanos() : budget.storageDeadline();
        try {
            if (budget != null) budget.checkWork();
            JsonNode context = store.context(plan);
            Object result = analysis.forecast(plan.forestId(), plan.startAt().atOffset(PlanPolicy.KST), plan.endAt().atOffset(PlanPolicy.KST),
                    plan.preferences().path("profile").asText(), plan.isSample(), requestId, budget, collection);
            deadline(end);
            List<AnalysisSlotDto> slots = new ArrayList<>();
            if (result instanceof List<?> rows) for (Object row : rows) {
                if (!(row instanceof AnalysisSlotDto slot) || !slot.forestId().equals(plan.forestId())
                        || slot.validAt().isBefore(plan.startAt()) || !slot.validAt().isBefore(plan.endAt())
                        || slot.phytoncide().path("isSample").asBoolean(!plan.isSample()) != plan.isSample()
                        || slot.visitScore().path("isSample").asBoolean(!plan.isSample()) != plan.isSample()
                        || !"UNKNOWN".equals(slot.safetyStatus()) || "UNSAFE".equals(slot.visitScore().path("status").asText())) throw AiAnalysisClient.invalid();
                slots.add(slot);
            }
            slots.sort(Comparator.comparing(AnalysisSlotDto::validAt));
            if (!plan.isSample()) ((ObjectNode) context).set("environmentRows", store.actualStamp(plan));
            ObjectNode fingerprint = mapper.createObjectNode(); fingerprint.set("context", context);
            if (budget != null) fingerprint.put("evaluationPolicyVersion", PlanEvaluationStore.AUTO_POLICY);
            fingerprint.put("planId", plan.id()); fingerprint.put("planVersion", plan.version()); fingerprint.put("startAt", plan.startAt().toString());
            fingerprint.put("endAt", plan.endAt().toString()); fingerprint.put("safetyStatus", "UNKNOWN"); fingerprint.put("mandatoryConditionsStatus", "UNKNOWN");
            ArrayNode refs = fingerprint.putArray("slots"); ArrayNode publicRefs = mapper.createArrayNode();
            for (AnalysisSlotDto slot : slots) {
                ObjectNode value = refs.addObject(); value.put("validAt", slot.validAt().toString());
                value.set("weather", mapper.valueToTree(slot.weather())); value.set("airObservation", mapper.valueToTree(slot.airObservation()));
                value.set("inputs", slot.phytoncide().path("inputs")); value.put("phytoncideId", slot.phytoncide().path("id").asText());
                value.put("visitScoreId", slot.visitScore().path("id").asText());
                publicRefs.addObject().put("validAt", slot.validAt().toString()).put("phytoncideId", slot.phytoncide().path("id").asText()).put("visitScoreId", slot.visitScore().path("id").asText());
            }
            if (!(result instanceof List<?>)) fingerprint.set("unavailable", mapper.valueToTree(result));
            String environment = hash(fingerprint);
            ObjectNode input = mapper.createObjectNode();
            ObjectNode snapshot = input.putObject("plan"); snapshot.put("id", plan.id()); snapshot.put("forestId", plan.forestId());
            snapshot.put("startAt", plan.startAt().toString()); snapshot.put("endAt", plan.endAt().toString());
            snapshot.put("version", plan.version()); snapshot.set("preferences", plan.preferences()); snapshot.put("isSample", plan.isSample());
            input.putObject("analysis").put("validAt", plan.startAt().toString()).put("safetyStatus", "UNKNOWN").put("mandatoryConditionsStatus", "UNKNOWN").putNull("visitScore");
            input.putNull("baseline"); input.put("environmentVersion", environment);
            JsonNode evaluated = ai.post("evaluate", input, requestId, budget == null ? Duration.ofNanos(end - System.nanoTime()) : budget.workRemaining());
            deadline(end);
            if (!"UNKNOWN".equals(evaluated.path("status").asText()) || !evaluated.path("requiresReplan").isBoolean()
                    || evaluated.path("requiresReplan").booleanValue() || !environment.equals(evaluated.path("environmentVersion").asText())
                    || !"TIME_OR_CONDITIONS_UNCONFIRMED".equals(evaluated.path("reason").asText())) throw AiAnalysisClient.invalid();
            ObjectNode summary = mapper.createObjectNode(); summary.put("planId", plan.id()); summary.put("planVersion", plan.version());
            summary.put("isSample", plan.isSample()); summary.put("policyVersion", budget == null ? PlanEvaluationStore.POLICY : PlanEvaluationStore.AUTO_POLICY);
            if (budget != null) summary.put("trigger", "AUTOMATIC");
            summary.put("status", "UNKNOWN"); summary.put("reason", evaluated.path("reason").asText());
            summary.put("requiresReplan", false); summary.put("environmentVersion", environment); summary.set("evidence", publicRefs);
            boolean coverage = slots.size() == Duration.between(plan.startAt(), plan.endAt()).toHours();
            for (int i = 0; i < slots.size(); i++) coverage &= slots.get(i).validAt().equals(plan.startAt().plusSeconds(i * 3600L));
            summary.put("completeWeatherCoverage", coverage);
            return budget == null ? store.finish(plan, context, slots, summary, requestId, started, end)
                    : store.finishAutomatic(plan, context, slots, summary, requestId, started, budget);
        } catch (RuntimeException error) {
            try {
                String code = error instanceof ApiFailure failure ? failure.getCode() : error instanceof MonitoringBudget.Exhausted exhausted ? exhausted.code() : "EVALUATION_FAILED";
                if (budget == null) store.failure(plan, requestId, started, code);
                else store.failureAutomatic(plan, requestId, started, code, budget);
            }
            catch (RuntimeException ignored) { /* Preserve original sanitized failure; never manufacture a stored success. */ }
            throw error;
        }
    }
    public static void fields(JsonNode value, Set<String> allowed) {
        if (value == null || !value.isObject()) throw ApiFailure.badRequest();
        value.fieldNames().forEachRemaining(key -> { if (!allowed.contains(key)) throw ApiFailure.badRequest(); });
    }
    public static void deadline(long deadline) {
        if (Thread.currentThread().isInterrupted() || System.nanoTime() >= deadline) throw new ApiFailure(HttpStatus.GATEWAY_TIMEOUT, "EVALUATION_TIMEOUT", "평가 시간이 초과되었습니다.");
    }
    private String hash(JsonNode value) {
        try { return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(mapper.writeValueAsBytes(canonical(value)))); }
        catch (java.security.NoSuchAlgorithmException | com.fasterxml.jackson.core.JsonProcessingException error) { throw new IllegalStateException("Fingerprint unavailable"); }
    }
    private JsonNode canonical(JsonNode value) {
        if (value.isObject()) {
            ObjectNode node = mapper.createObjectNode(); List<String> keys = new ArrayList<>(); value.fieldNames().forEachRemaining(keys::add);
            Collections.sort(keys); for (String key : keys) node.set(key, canonical(value.get(key))); return node;
        }
        if (value.isArray()) { ArrayNode node = mapper.createArrayNode(); for (JsonNode child : value) node.add(canonical(child)); return node; }
        return value;
    }
}
