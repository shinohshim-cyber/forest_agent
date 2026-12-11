package com.forestagent.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.forestagent.exception.ApiFailure;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.Map;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class ExternalJsonClient {
    private final ExecutorService requests = Executors.newVirtualThreadPerTaskExecutor();

    @PreDestroy
    public void close() { requests.shutdownNow(); }

    public enum Operation {
        WEATHER("https://apis.data.go.kr/1360000/VilageFcstInfoService_2.0/getVilageFcst"),
        AIR("https://apis.data.go.kr/B552584/ArpltnInforInqireSvc/getMsrstnAcctoRltmMesureDnsty"),
        AIR_STATIONS("https://apis.data.go.kr/B552584/MsrstnInfoInqireSvc/getMsrstnList"),
        LOCAL("https://dapi.kakao.com/v2/local/search/keyword.json");

        private final String url;
        Operation(String url) { this.url = url; }
    }

    public static long deadline() { return System.nanoTime() + Duration.ofSeconds(20).toNanos(); }

    public JsonNode get(Operation operation, Map<String, String> parameters, String authorization, long deadline) {
        return get(operation, parameters, authorization, deadline, null);
    }

    public JsonNode get(Operation operation, Map<String, String> parameters, String authorization, long deadline,
            com.forestagent.service.MonitoringBudget.Plan monitoring) {
        if (monitoring != null) {
            com.forestagent.config.MonitoringExecutionGate.requireApproved();
            deadline = System.nanoTime() + Math.min(deadline - System.nanoTime(), monitoring.workRemaining().toNanos());
        }
        for (int attempt = 0; attempt < (monitoring == null ? 2 : 1); attempt++) {
            long remaining = Duration.ofNanos(deadline - System.nanoTime()).toMillis();
            if (remaining < 100) throw timeout();
            if (monitoring != null) {
                var supplier = switch (operation) {
                    case WEATHER -> com.forestagent.service.MonitoringTrial.Supplier.WEATHER;
                    case AIR -> com.forestagent.service.MonitoringTrial.Supplier.AIR;
                    default -> throw new IllegalArgumentException("Monitoring supplier not allowed");
                };
                monitoring.beforeHttp(supplier);
            }
            Future<JsonNode> pending = requests.submit(() -> read(operation, parameters, authorization, remaining));
            try {
                JsonNode result = pending.get(remaining, TimeUnit.MILLISECONDS);
                if (System.nanoTime() >= deadline) throw timeout();
                if (monitoring != null) monitoring.checkWork();
                return result;
            } catch (TimeoutException error) {
                pending.cancel(true);
                throw timeout();
            } catch (InterruptedException error) {
                pending.cancel(true);
                Thread.currentThread().interrupt();
                throw timeout();
            } catch (ExecutionException execution) {
                Throwable reason = execution.getCause();
                if (reason instanceof ApiFailure error) throw error;
                if (reason instanceof RestClientResponseException error) {
                    int status = error.getStatusCode().value();
                    if (status == 429) {
                        throw new ApiFailure(HttpStatus.TOO_MANY_REQUESTS, "EXTERNAL_RATE_LIMIT",
                                "외부 공급원 호출 한도에 도달했습니다.");
                    }
                    if (status >= 500 && attempt == 0 && monitoring == null) continue;
                    if (status == 401 || status == 403) {
                        throw new AuthenticationFailure(status, error.getResponseBodyAsString());
                    }
                    throw new ApiFailure(HttpStatus.BAD_GATEWAY,
                            "EXTERNAL_HTTP_ERROR",
                            "외부 공급원 요청을 완료하지 못했습니다.");
                }
                if (reason instanceof ResourceAccessException error) {
                    if (attempt == 0 && monitoring == null) continue;
                    Throwable cause = error;
                    while (cause != null) {
                        if (cause instanceof SocketTimeoutException) throw timeout();
                        cause = cause.getCause();
                    }
                    throw new ApiFailure(HttpStatus.BAD_GATEWAY, "EXTERNAL_CONNECTION_ERROR",
                            "외부 공급원에 연결할 수 없습니다.");
                }
                // Never propagate upstream messages/URIs that may contain a service key.
                throw invalidResponse();
            }
        }
        throw timeout();
    }

    /** Diagnostic metadata contains fixed identifiers only; never retains the upstream body/cause. */
    public static final class AuthenticationFailure extends ApiFailure {
        private final int upstreamStatus;
        private final String providerReason;

        private AuthenticationFailure(int upstreamStatus, String body) {
            super(HttpStatus.BAD_GATEWAY, "EXTERNAL_AUTH_ERROR", "외부 공급원 요청을 완료하지 못했습니다.");
            this.upstreamStatus = upstreamStatus;
            this.providerReason = java.util.List.of("SERVICE_KEY_IS_NOT_REGISTERED_ERROR",
                    "SERVICE_ACCESS_DENIED_ERROR", "DEADLINE_HAS_EXPIRED_ERROR",
                    "LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS_ERROR", "IP_BLOCKED")
                    .stream().filter(body::contains).findFirst().orElse("UNCLASSIFIED_AUTH_RESPONSE");
        }

        public int upstreamStatus() { return upstreamStatus; }
        public String providerReason() { return providerReason; }
    }

    private JsonNode read(Operation operation, Map<String, String> parameters, String authorization, long remaining) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(Math.min(5000, remaining / 2)));
        factory.setReadTimeout(Duration.ofMillis(Math.min(5000, remaining / 2)));
        UriComponentsBuilder uri = UriComponentsBuilder.fromUriString(operation.url);
        parameters.forEach(uri::queryParam);
        RestClient.RequestHeadersSpec<?> request = RestClient.builder().requestFactory(factory)
                .build().get().uri(uri.build().encode().toUri());
        if (authorization != null) request.header("Authorization", authorization);
        JsonNode result = request.retrieve().body(JsonNode.class);
        if (result == null) throw invalidResponse();
        return result;
    }

    public static ApiFailure invalidResponse() {
        return new ApiFailure(HttpStatus.BAD_GATEWAY, "EXTERNAL_RESPONSE_INVALID",
                "외부 공급원 응답을 검증할 수 없습니다.");
    }

    public static ApiFailure timeout() {
        return new ApiFailure(HttpStatus.GATEWAY_TIMEOUT, "EXTERNAL_TIMEOUT",
                "외부 공급원 응답 시간이 초과되었습니다.");
    }
}
