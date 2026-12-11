package com.forestagent.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.forestagent.dto.ProposalDto;
import com.forestagent.service.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("db")
public class PlanEvaluationController {
    private final PlanEvaluationService evaluations;
    private final ProposalDecisionService decisions;
    private final NotificationService notifications;
    private final PlanReplanningService replanning;
    public PlanEvaluationController(PlanEvaluationService evaluations, ProposalDecisionService decisions, NotificationService notifications, PlanReplanningService replanning) {
        this.evaluations = evaluations; this.decisions = decisions; this.notifications = notifications;
        this.replanning = replanning;
    }
    @PostMapping("/api/plans/{id}/replan")
    public com.forestagent.dto.PlanReplanningDto replan(@PathVariable String id, @RequestBody JsonNode body, HttpServletRequest request) { return replanning.request(id, body, (String) request.getAttribute("requestId")); }
    @PostMapping("/api/plans/{id}/approve")
    public Object approve(@PathVariable String id, @RequestBody JsonNode body, HttpServletRequest request) { return decisions.approve(id, body, (String) request.getAttribute("requestId")); }
    @PostMapping("/api/plans/{id}/evaluate")
    public JsonNode evaluate(@PathVariable String id, @RequestBody JsonNode body, HttpServletRequest request) { return evaluations.evaluate(id, body, (String) request.getAttribute("requestId")); }
    @GetMapping("/api/plans/{id}/evaluation")
    public JsonNode latest(@PathVariable String id, @RequestParam boolean isSample, @RequestParam(defaultValue = "manual") String source) { return evaluations.latest(id, isSample, source); }
    @PostMapping("/api/plans/{id}/reject")
    public ProposalDto reject(@PathVariable String id, @RequestBody JsonNode body) { return decisions.reject(id, body); }
    @PatchMapping("/api/notifications/{id}/read")
    public com.forestagent.dto.NotificationDto read(@PathVariable String id, @RequestParam boolean isSample) { return notifications.read(id, isSample); }
}
