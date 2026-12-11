package com.forestagent.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.forestagent.exception.ApiFailure;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.Set;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class AiAnalysisClient {
    private final RestClient client;
    private final String token;
    private final ExecutorService executor;

    public AiAnalysisClient(@Qualifier("aiWorkRestClient") RestClient client,
            @Value("${forest.internal-api-token}") String token,
            @Qualifier("aiWorkExecutor") ExecutorService executor) {
        this.client = client;
        this.token = token;
        this.executor = executor;
    }

    public JsonNode post(String operation, JsonNode input, String requestId) {
        return post(operation, input, requestId, Duration.ofSeconds(operation.equals("chat") || operation.equals("recommend") ? 110 : 30));
    }

    public JsonNode post(String operation, JsonNode input, String requestId, Duration remaining) {
        if (remaining.isNegative() || remaining.isZero()) throw new ApiFailure(HttpStatus.GATEWAY_TIMEOUT, "AI_TIMEOUT", "분석 요청 시간이 초과되었습니다.");
        String path = switch (operation) {
            case "evaluate" -> "/internal/plans/evaluate";
            case "replan" -> "/internal/plans/replan";
            case "phytoncide" -> "/internal/analysis/phytoncide";
            case "visit-score" -> "/internal/analysis/visit-score";
            case "chat" -> "/internal/ai/chat";
            case "recommend" -> "/internal/ai/recommend";
            default -> throw ApiFailure.badRequest();
        };
        Future<JsonNode> task = executor.submit(() -> client.post().uri(path)
                .header("X-Internal-Token", token).header("X-Request-Id", requestId)
                .body(input).retrieve().body(JsonNode.class));
        try {
            long cap = Duration.ofSeconds(operation.equals("chat") || operation.equals("recommend") ? 110 : 30).toNanos();
            JsonNode result = task.get(Math.min(cap, remaining.toNanos()), TimeUnit.NANOSECONDS);
            if (result == null || !result.isObject()) throw invalid();
            return result;
        } catch (TimeoutException error) {
            task.cancel(true);
            throw new ApiFailure(HttpStatus.GATEWAY_TIMEOUT, "AI_TIMEOUT", "분석 응답 시간이 초과되었습니다.");
        } catch (InterruptedException error) {
            task.cancel(true);
            Thread.currentThread().interrupt();
            throw new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "AI_CANCELLED", "요청이 취소되었습니다.");
        } catch (ExecutionException error) {
            Throwable cause = error.getCause();
            if (cause instanceof RestClientResponseException response) {
                HttpStatus status = switch (response.getStatusCode().value()) {
                    case 429 -> HttpStatus.TOO_MANY_REQUESTS;
                    case 503 -> HttpStatus.SERVICE_UNAVAILABLE;
                    case 504 -> HttpStatus.GATEWAY_TIMEOUT;
                    default -> HttpStatus.BAD_GATEWAY;
                };
                String code = "AI_REQUEST_FAILED";
                try {
                    JsonNode failure = response.getResponseBodyAs(JsonNode.class);
                    String candidate = failure == null ? "" : failure.path("code").asText();
                    if (Set.of("LLM_TIMEOUT", "LLM_NOT_CONFIGURED", "LLM_OUTPUT_INVALID", "LLM_AUTH_FAILED",
                            "LLM_RATE_LIMIT", "LLM_CONNECTION_FAILED", "LLM_REQUEST_FAILED", "LLM_MODEL_NOT_AVAILABLE",
                            "SPRING_FEATURE_UNAVAILABLE", "AGENT_DEADLINE_EXCEEDED", "TOOL_CALL_LIMIT", "TOOL_RESPONSE_INVALID").contains(candidate)) code = candidate;
                } catch (RuntimeException ignored) { /* Never expose an upstream body or error message. */ }
                throw new ApiFailure(status, code, "AI 연동 조건 또는 응답을 확인해주세요.");
            }
            throw invalid();
        }
    }

    public static ApiFailure invalid() {
        return new ApiFailure(HttpStatus.BAD_GATEWAY, "AI_RESPONSE_INVALID", "분석 응답을 검증할 수 없습니다.");
    }
}
