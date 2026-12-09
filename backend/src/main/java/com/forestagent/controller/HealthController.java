package com.forestagent.controller;

import com.forestagent.dto.AiHealthResponse;
import com.forestagent.dto.HealthResponse;
import com.forestagent.service.HealthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/health")
public class HealthController {
    private final HealthService service;

    public HealthController(HealthService service) {
        this.service = service;
    }

    @GetMapping
    public HealthResponse health() {
        return service.getHealth();
    }

    @GetMapping("/ai")
    public AiHealthResponse aiHealth(HttpServletRequest request) {
        return service.getAiHealth((String) request.getAttribute("requestId"));
    }
}
