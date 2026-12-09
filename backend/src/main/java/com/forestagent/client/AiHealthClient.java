package com.forestagent.client;

import com.forestagent.dto.AiHealthResponse;
import com.forestagent.exception.UpstreamException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class AiHealthClient {
    private final RestClient client;

    public AiHealthClient(RestClient aiRestClient) {
        this.client = aiRestClient;
    }

    public AiHealthResponse getHealth(String requestId) {
        try {
            AiHealthResponse result = client.get().uri("/health")
                    .header("X-Request-Id", requestId).retrieve().body(AiHealthResponse.class);
            if (result == null || !"UP".equals(result.status())) {
                throw new UpstreamException();
            }
            return result;
        } catch (RestClientException error) {
            throw new UpstreamException();
        }
    }
}
