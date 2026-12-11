package com.forestagent.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.forestagent.dto.ProposalDto;
import com.forestagent.service.DemoReplanningService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("db")
public class DemoReplanningController {
    private final DemoReplanningService demo;
    public DemoReplanningController(DemoReplanningService demo) { this.demo = demo; }
    @GetMapping("/api/plans/{id}/demo-scenario")
    public Object scenario(@PathVariable String id, @RequestParam boolean isSample) { return demo.capability(id, isSample); }
    @PostMapping("/api/plans/{id}/demo-replan")
    public ProposalDto request(@PathVariable String id, @RequestBody JsonNode body, HttpServletRequest request) {
        return demo.request(id, body, (String) request.getAttribute("requestId"));
    }
}
