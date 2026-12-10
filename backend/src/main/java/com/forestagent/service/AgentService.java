package com.forestagent.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.forestagent.client.AiAnalysisClient;
import com.forestagent.dto.ChatRequestDto;
import com.forestagent.exception.ApiFailure;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@Profile("db")
public class AgentService {
    private final ChatStore store;
    private final AiAnalysisClient ai;
    private final ForestService forests;
    private final AnalysisService analyses;
    private final ObjectMapper mapper;
    private final Set<Long> active = ConcurrentHashMap.newKeySet();

    public AgentService(ChatStore store, AiAnalysisClient ai, ForestService forests, AnalysisService analyses, ObjectMapper mapper) {
        this.store = store; this.ai = ai; this.forests = forests; this.analyses = analyses; this.mapper = mapper;
    }

    public JsonNode chat(ChatRequestDto request, String requestId, boolean recommend) {
        if (request == null || request.message() == null || request.message().isBlank() || request.message().length() > 2000) throw ApiFailure.badRequest();
        long session = store.session(request.sessionId(), request.isSample());
        if (!active.add(session)) throw new ApiFailure(HttpStatus.CONFLICT, "SESSION_BUSY", "해당 세션의 요청이 진행 중입니다.");
        long deadline = System.nanoTime() + Duration.ofSeconds(110).toNanos();
        try {
            ObjectNode input = store.begin(session, request.message(), request.isSample(), requestId);
            JsonNode draft = ai.post(recommend ? "recommend" : "chat", input, requestId);
            validate(draft, request.isSample(), requestId);
            if (System.nanoTime() >= deadline || Thread.currentThread().isInterrupted())
                throw new ApiFailure(HttpStatus.GATEWAY_TIMEOUT, "AGENT_DEADLINE_EXCEEDED", "요청 시간이 초과되었습니다.");
            return store.finish(session, draft, requestId);
        } catch (ApiFailure error) {
            store.fail(requestId, error.getCode());
            throw error;
        } catch (RuntimeException error) {
            store.fail(requestId, "AGENT_FAILED");
            throw error;
        } finally {
            active.remove(session);
        }
    }

    private void validate(JsonNode draft, boolean sample, String requestId) {
        Set<String> allowed = Set.of("sessionId", "messageId", "requestId", "intent", "conditions", "answer", "status",
                "missingFields", "recommendations", "evidence", "warnings", "toolSummary", "provider", "model");
        draft.fieldNames().forEachRemaining(key -> { if (!allowed.contains(key)) throw AiAnalysisClient.invalid(); });
        if (!Set.of("ANSWERED", "CLARIFICATION", "NO_MATCH", "PARTIAL").contains(draft.path("status").asText())
                || !draft.path("answer").isTextual() || draft.path("answer").asText().length() > 6000
                || !draft.path("recommendations").isArray() || draft.path("recommendations").size() > 3
                || !draft.path("evidence").isArray() || draft.path("evidence").size() > 10
                || !draft.path("toolSummary").isArray() || draft.path("toolSummary").size() > 12) throw AiAnalysisClient.invalid();
        var conditions = draft.path("conditions");
        if (!conditions.isObject()) throw AiAnalysisClient.invalid();
        Set<String> keys = Set.of("departureArea", "startDate", "endDate", "transportType", "maxTravelMinutes", "preferredTime", "avoidRain", "profile");
        conditions.fieldNames().forEachRemaining(key -> { if (!keys.contains(key)) throw AiAnalysisClient.invalid(); });
        AnalysisService.validateProfile(conditions.path("profile").asText());
        Set<String> tools = Set.of("forests", "detail", "weather", "air", "model", "calculate_phytoncide", "calculate_visit_score");
        for (JsonNode tool : draft.path("toolSummary")) if (!tools.contains(tool.asText())) throw AiAnalysisClient.invalid();
        for (JsonNode evidence : draft.path("evidence")) {
            var forest = forests.detail(evidence.path("forest").path("id").asText(), sample);
            if (!forest.name().equals(evidence.path("forest").path("name").asText())
                    || evidence.path("forest").path("isSample").asBoolean(!sample) != sample) throw AiAnalysisClient.invalid();
        }
        for (JsonNode item : draft.path("recommendations")) {
            if (!"PHYTONCIDE".equals(conditions.path("profile").asText()) || conditions.path("avoidRain").asBoolean()
                    || !conditions.path("maxTravelMinutes").isNull() || !conditions.path("preferredTime").isNull()) throw AiAnalysisClient.invalid();
            var verified = analyses.at(item.path("forestId").asText(), OffsetDateTime.parse(item.path("startAt").asText()),
                    "PHYTONCIDE", sample, requestId);
            JsonNode snapshot = mapper.valueToTree(verified);
            if (!"AVAILABLE".equals(snapshot.path("phytoncide").path("status").asText())
                    || !snapshot.path("phytoncide").path("concentrationNgSm3").equals(item.path("analysis").path("phytoncide").path("concentrationNgSm3"))) throw AiAnalysisClient.invalid();
            ((ObjectNode) item).set("analysis", snapshot);
        }
    }
}
