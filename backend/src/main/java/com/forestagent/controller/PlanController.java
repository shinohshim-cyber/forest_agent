package com.forestagent.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.forestagent.dto.*;
import com.forestagent.service.PlanService;
import com.forestagent.service.PlanStore;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("db")
@RequestMapping("/api/plans")
public class PlanController {
    private final PlanService service;
    private final PlanStore store;
    public PlanController(PlanService service, PlanStore store) { this.service = service; this.store = store; }
    @GetMapping
    public PageDto<PlanDto> list(@RequestParam(defaultValue = "false") boolean isSample,
            @RequestParam(required = false) String status, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) { return store.list(isSample, status, page, size); }
    @GetMapping("/{id}")
    public PlanDto detail(@PathVariable String id, @RequestParam(defaultValue = "false") boolean isSample) { return store.detail(id, isSample); }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlanDto create(@RequestBody JsonNode value, HttpServletRequest request) { return service.create(value, (String) request.getAttribute("requestId")); }
    @PutMapping("/{id}")
    public PlanDto update(@PathVariable String id, @RequestBody JsonNode value, HttpServletRequest request) { return service.update(id, value, (String) request.getAttribute("requestId")); }
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable String id, @RequestParam(defaultValue = "false") boolean isSample,
            @RequestHeader(value = "If-Match", required = false) String version) { service.cancel(id, isSample, version); }
}
