package com.forestagent.controller;

import com.forestagent.dto.MonitoringStatusDto;
import com.forestagent.service.MonitoringCoordinator;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("db")
public class MonitoringController {
    private final MonitoringCoordinator coordinator;
    public MonitoringController(MonitoringCoordinator coordinator) { this.coordinator = coordinator; }
    @GetMapping("/api/monitoring/status")
    public MonitoringStatusDto status() { return coordinator.status(); }
}
