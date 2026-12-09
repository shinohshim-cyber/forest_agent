package com.forestagent.controller;

import com.forestagent.exception.ApiFailure;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("bootstrap")
public class DatabaseUnavailableController {
    @GetMapping({"/api/forests", "/api/forests/{id}", "/api/forests/{id}/weather",
            "/api/forests/{id}/air-quality", "/internal/forests", "/internal/forests/{id}",
            "/internal/weather", "/internal/air-quality"})
    public Object unavailable() {
        throw new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "DATABASE_NOT_CONFIGURED",
                "현재는 DB 미연결 실행 모드입니다.");
    }
}
