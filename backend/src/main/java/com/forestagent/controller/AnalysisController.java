package com.forestagent.controller;

import com.forestagent.service.AnalysisService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.OffsetDateTime;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("db")
@RequestMapping("/api/forests/{id}")
public class AnalysisController {
    private final AnalysisService service;

    public AnalysisController(AnalysisService service) { this.service = service; }

    @GetMapping("/forecast")
    public Object forecast(@PathVariable String id, @RequestParam OffsetDateTime from, @RequestParam OffsetDateTime to,
            @RequestParam(defaultValue = "BALANCED") String profile, @RequestParam(defaultValue = "false") boolean isSample,
            HttpServletRequest request) {
        return service.forecast(id, from, to, profile, isSample, (String) request.getAttribute("requestId"));
    }

    @GetMapping("/analysis")
    public Object analysis(@PathVariable String id, @RequestParam OffsetDateTime validAt,
            @RequestParam(defaultValue = "BALANCED") String profile, @RequestParam(defaultValue = "false") boolean isSample,
            HttpServletRequest request) {
        return service.at(id, validAt, profile, isSample, (String) request.getAttribute("requestId"));
    }
}
