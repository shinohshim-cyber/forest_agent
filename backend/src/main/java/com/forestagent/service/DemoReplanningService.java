package com.forestagent.service;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.forestagent.client.AiAnalysisClient;
import com.forestagent.config.DemoReplanningConfig;
import com.forestagent.dto.*;
import com.forestagent.exception.ApiFailure;
import com.forestagent.utils.RequestValues;
import java.time.*;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("db")
public class DemoReplanningService {
    public record Prepared(PlanDto plan, JsonNode context, List<AnalysisSlotDto> slots, ObjectNode summary,
            PlanCommand original, PlanCommand target, long deadline, Instant started) {}
    private final DemoReplanningConfig config;
    private final PlanStore plans;
    private final PlanEvaluationStore context;
    private final AnalysisService analysis;
    private final AiAnalysisClient ai;
    private final ObjectMapper mapper;
    private final DemoReplanningStore store;
    public DemoReplanningService(DemoReplanningConfig config, PlanStore plans, PlanEvaluationStore context,
            AnalysisService analysis, AiAnalysisClient ai, ObjectMapper mapper, DemoReplanningStore store) {
        this.config = config; this.plans = plans; this.context = context; this.analysis = analysis;
        this.ai = ai; this.mapper = mapper; this.store = store;
    }
    public Object capability(String id, boolean sample) {
        var plan = plans.detail(id, sample);
        if (!config.enabled() || !eligible(plan)) return Map.of("enabled", false);
        return Map.of("enabled", true, "scenarioId", DemoReplanningConfig.SCENARIO, "evidenceKind", DemoReplanningConfig.KIND,
                "proposalPolicyVersion", DemoReplanningConfig.POLICY, "alternativeStartAt", DemoReplanningConfig.ALTERNATIVE,
                "alternativeEndAt", DemoReplanningConfig.START);
    }
    public ProposalDto request(String id, JsonNode body, String requestId) {
        PlanEvaluationService.fields(body, Set.of("scenarioId", "expectedVersion", "isSample", "acknowledgeSyntheticScenario"));
        if (!body.path("scenarioId").isTextual() || !DemoReplanningConfig.SCENARIO.equals(body.path("scenarioId").asText())) throw ApiFailure.badRequest();
        var plan = validated(id, body);
        return store.generate(prepare(plan, requestId), requestId);
    }
    public PlanDto approve(String id, JsonNode body, String requestId) {
        PlanEvaluationService.fields(body, Set.of("proposalId", "expectedVersion", "isSample", "acknowledgeApproval", "acknowledgeSyntheticScenario"));
        if (!body.path("proposalId").isTextual() || !body.path("acknowledgeApproval").isBoolean()) throw ApiFailure.badRequest();
        long proposal = RequestValues.id(body.path("proposalId").asText());
        if (!body.path("acknowledgeApproval").booleanValue()) throw PlanPolicy.failure("APPROVAL_ACKNOWLEDGEMENT_REQUIRED", "제안 승인을 확인해주세요.");
        var plan = validated(id, body);
        store.precheck(plan, proposal);
        return store.approve(prepare(plan, requestId), proposal);
    }
    private PlanDto validated(String id, JsonNode body) {
        if (!body.path("isSample").isBoolean() || !body.path("expectedVersion").isTextual()
                || !body.path("acknowledgeSyntheticScenario").isBoolean()) throw ApiFailure.badRequest();
        long version = PlanPolicy.version(body.path("expectedVersion").asText());
        if (!config.enabled()) throw PlanPolicy.failure("DEMO_NOT_ENABLED", "가상 시연은 비활성입니다.");
        if (!body.path("acknowledgeSyntheticScenario").booleanValue()) throw PlanPolicy.failure("SYNTHETIC_ACKNOWLEDGEMENT_REQUIRED", "가상 운영 시나리오임을 확인해주세요.");
        var plan = plans.detail(id, body.path("isSample").booleanValue());
        ObservationTrialPolicy.ordinaryOnly(plan);
        if (!plan.version().equals(Long.toString(version))) throw PlanPolicy.failure("PLAN_VERSION_CONFLICT", "최신 일정 버전을 확인해주세요.");
        if (!"SCHEDULED".equals(plan.status()) || !plan.startAt().isAfter(Instant.now())) throw PlanPolicy.failure("PLAN_NOT_ACTIVE", "미래의 활성 일정만 시연할 수 있습니다.");
        if (!eligible(plan)) throw PlanPolicy.failure("DEMO_PLAN_NOT_ELIGIBLE", "승인된 가상 산림·기간·조건만 시연할 수 있습니다.");
        return plan;
    }
    public static boolean eligible(PlanDto plan) {
        return plan.isSample() && "900001".equals(plan.forestId()) && "SCHEDULED".equals(plan.status())
                && plan.startAt().equals(DemoReplanningConfig.START) && plan.endAt().equals(DemoReplanningConfig.END)
                && plan.startAt().isAfter(Instant.now()) && "PHYTONCIDE".equals(plan.preferences().path("profile").asText())
                && PlanPolicy.VERSION.equals(plan.storagePolicyVersion()) && !plan.preferences().path("avoidRain").asBoolean()
                && !plan.preferences().hasNonNull("maxTravelMinutes") && !plan.preferences().hasNonNull("preferredTime");
    }
    private Prepared prepare(PlanDto plan, String requestId) {
        Instant started = Instant.now(); long deadline = System.nanoTime() + Duration.ofSeconds(35).toNanos();
        JsonNode before = context.context(plan);
        Object result = analysis.forecast(plan.forestId(), DemoReplanningConfig.ALTERNATIVE.atOffset(PlanPolicy.KST),
                DemoReplanningConfig.END.atOffset(PlanPolicy.KST), "PHYTONCIDE", true, requestId);
        PlanEvaluationService.deadline(deadline);
        if (!(result instanceof List<?> rows) || rows.size() != 2) throw AiAnalysisClient.invalid();
        List<AnalysisSlotDto> slots = new ArrayList<>();
        ObjectNode fingerprint = mapper.createObjectNode(); fingerprint.set("context", before);
        fingerprint.put("planId", plan.id()); fingerprint.put("basePlanVersion", plan.version());
        fingerprint.put("scenarioDigest", config.digest()); fingerprint.put("proposalPolicyVersion", DemoReplanningConfig.POLICY);
        var refs = fingerprint.putArray("sources"); var ids = mapper.createArrayNode();
        for (int i = 0; i < 2; i++) {
            if (!(rows.get(i) instanceof AnalysisSlotDto slot) || !slot.forestId().equals("900001")
                    || !slot.validAt().equals(DemoReplanningConfig.ALTERNATIVE.plusSeconds(i * 3600L))
                    || !(slot.weather() instanceof WeatherDto weather) || !weather.id().equals(i == 0 ? "900102" : "900103")
                    || !weather.isSample() || !"UNKNOWN".equals(slot.safetyStatus())
                    || !"AVAILABLE".equals(slot.phytoncide().path("status").asText())
                    || !slot.phytoncide().path("isSample").asBoolean()
                    || !"UNAVAILABLE".equals(slot.visitScore().path("status").asText())
                    || !slot.visitScore().path("isSample").asBoolean() || !slot.visitScore().path("score").isNull()) throw AiAnalysisClient.invalid();
            slots.add(slot);
            var ref = refs.addObject(); ref.set("weather", mapper.valueToTree(weather)); ref.set("phytoncideInputs", slot.phytoncide().path("inputs"));
            ref.put("phytoncideId", slot.phytoncide().path("id").asText()); ref.put("visitScoreId", slot.visitScore().path("id").asText());
            ids.addObject().put("weatherId", weather.id()).put("phytoncideId", slot.phytoncide().path("id").asText()).put("visitScoreId", slot.visitScore().path("id").asText());
        }
        String environment = DemoReplanningConfig.hash(fingerprint);
        ObjectNode snapshot = mapper.createObjectNode(); snapshot.put("id", plan.id()); snapshot.put("forestId", plan.forestId());
        snapshot.put("startAt", plan.startAt().toString()); snapshot.put("endAt", plan.endAt().toString());
        snapshot.put("version", plan.version()); snapshot.set("preferences", plan.preferences()); snapshot.put("isSample", true);
        ObjectNode input = mapper.createObjectNode(); input.set("plan", snapshot);
        input.set("analysis", synthetic(plan.startAt(), "UNSAFE", "VIOLATED")); input.putNull("baseline"); input.put("environmentVersion", environment);
        var evaluation = ai.post("evaluate", input, requestId, Duration.ofNanos(deadline - System.nanoTime()));
        if (!"UNSAFE".equals(evaluation.path("status").asText()) || !evaluation.path("requiresReplan").isBoolean()
                || !evaluation.path("requiresReplan").booleanValue() || !environment.equals(evaluation.path("environmentVersion").asText())
                || !"CONFIRMED_RISK".equals(evaluation.path("reason").asText())) throw AiAnalysisClient.invalid();
        ObjectNode replan = mapper.createObjectNode(); replan.set("plan", snapshot); replan.set("evaluation", evaluation);
        var candidate = replan.putArray("candidates").addObject(); candidate.put("forestId", "900001"); candidate.put("isSample", true);
        candidate.put("startAt", DemoReplanningConfig.ALTERNATIVE.toString()); candidate.put("endAt", DemoReplanningConfig.START.toString());
        candidate.set("analysis", synthetic(DemoReplanningConfig.ALTERNATIVE, "SAFE_CONFIRMED", "CONFIRMED"));
        var draft = ai.post("replan", replan, requestId, Duration.ofNanos(deadline - System.nanoTime()));
        var proposed = draft.path("candidate");
        try {
            if (!"PROPOSED".equals(draft.path("status").asText())
                    || !"CONDITIONAL_RISK_OR_CONSTRAINT_RESOLUTION_REQUIRES_REVALIDATION".equals(draft.path("reason").asText())
                    || !"900001".equals(proposed.path("forestId").asText()) || !proposed.path("isSample").isBoolean()
                    || !proposed.path("isSample").booleanValue()
                    || !Instant.parse(proposed.path("startAt").asText()).equals(DemoReplanningConfig.ALTERNATIVE)
                    || !Instant.parse(proposed.path("endAt").asText()).equals(DemoReplanningConfig.START)
                    || !Instant.parse(proposed.path("analysis").path("validAt").asText()).equals(DemoReplanningConfig.ALTERNATIVE)
                    || !"SAFE_CONFIRMED".equals(proposed.path("analysis").path("safetyStatus").asText())
                    || !"CONFIRMED".equals(proposed.path("analysis").path("mandatoryConditionsStatus").asText())
                    || !proposed.path("analysis").path("visitScore").isNull()) throw AiAnalysisClient.invalid();
        } catch (DateTimeException error) { throw AiAnalysisClient.invalid(); }
        ObjectNode summary = mapper.createObjectNode(); summary.put("planId", plan.id()); summary.put("basePlanVersion", plan.version());
        summary.put("isSample", true); summary.put("evidenceKind", DemoReplanningConfig.KIND); summary.put("scenarioId", DemoReplanningConfig.SCENARIO);
        summary.put("scenarioDigest", config.digest()); summary.put("proposalPolicyVersion", DemoReplanningConfig.POLICY);
        summary.put("forestId", "900001"); summary.put("startAt", plan.startAt().toString()); summary.put("endAt", plan.endAt().toString());
        summary.put("alternativeStartAt", DemoReplanningConfig.ALTERNATIVE.toString()); summary.put("alternativeEndAt", DemoReplanningConfig.START.toString());
        summary.put("preferencesHash", DemoReplanningConfig.hash(plan.preferences())); summary.put("environmentVersion", environment);
        summary.put("result", "PROPOSED"); summary.set("sourceReferences", ids);
        return new Prepared(plan, before, List.copyOf(slots), summary, command(plan, plan.startAt(), plan.endAt()),
                command(plan, DemoReplanningConfig.ALTERNATIVE, DemoReplanningConfig.START), deadline, started);
    }
    private ObjectNode synthetic(Instant at, String safety, String conditions) {
        return mapper.createObjectNode().put("validAt", at.toString()).put("safetyStatus", safety).put("mandatoryConditionsStatus", conditions).putNull("visitScore");
    }
    private PlanCommand command(PlanDto p, Instant from, Instant to) {
        return new PlanCommand(900001L, from.atOffset(PlanPolicy.KST), to.atOffset(PlanPolicy.KST), p.preferences(), true, true,
                p.sessionId() == null ? null : Long.parseLong(p.sessionId()), null, null, Long.parseLong(p.version()));
    }
}
