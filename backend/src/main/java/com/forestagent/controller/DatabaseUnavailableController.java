package com.forestagent.controller;

import com.forestagent.exception.ApiFailure;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("bootstrap")
public class DatabaseUnavailableController {
    @GetMapping({"/api/monitoring/status", "/api/plans/{id}/demo-scenario", "/api/forests", "/api/forests/{id}", "/api/forests/{id}/weather",
            "/api/forests/{id}/air-quality", "/internal/forests", "/internal/forests/{id}",
            "/internal/weather", "/internal/air-quality", "/internal/phytoncide-models/{version}",
            "/api/forests/{id}/analysis", "/api/forests/{id}/forecast", "/api/ai/sessions", "/api/ai/sessions/{id}/messages",
            "/api/plans", "/api/plans/{id}", "/api/plans/{id}/recommendations", "/api/notifications", "/api/plans/{id}/evaluation"})
    public Object unavailable() {
        throw new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "DATABASE_NOT_CONFIGURED",
                "현재는 DB 미연결 실행 모드입니다.");
    }

    @PostMapping({"/api/plans/{id}/demo-replan", "/api/ai/chat", "/api/ai/recommend", "/api/plans", "/api/plans/{id}/evaluate", "/api/plans/{id}/reject", "/api/plans/{id}/replan", "/api/plans/{id}/approve"})
    public Object agentUnavailable() { return unavailable(); }

    @org.springframework.web.bind.annotation.PutMapping("/api/plans/{id}")
    public Object planUpdateUnavailable() { return unavailable(); }

    @org.springframework.web.bind.annotation.DeleteMapping("/api/plans/{id}")
    public Object planCancelUnavailable() { return unavailable(); }

    @org.springframework.web.bind.annotation.PatchMapping("/api/notifications/{id}/read")
    public Object notificationReadUnavailable() { return unavailable(); }
}
