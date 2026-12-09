package com.forestagent.service;

import com.forestagent.client.AiHealthClient;
import com.forestagent.dto.AiHealthResponse;
import com.forestagent.dto.HealthResponse;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Service;

@Service
public class HealthService {
    private final AiHealthClient aiClient;
    private final Environment environment;

    public HealthService(AiHealthClient aiClient, Environment environment) {
        this.aiClient = aiClient;
        this.environment = environment;
    }

    public HealthResponse getHealth() {
        return new HealthResponse("UP", environment.acceptsProfiles(Profiles.of("bootstrap"))
                ? "NOT_CONNECTED" : "NOT_CHECKED");
    }

    public AiHealthResponse getAiHealth(String requestId) {
        return aiClient.getHealth(requestId);
    }
}
