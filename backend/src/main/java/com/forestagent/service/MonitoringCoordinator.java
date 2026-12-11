package com.forestagent.service;

import com.forestagent.dto.MonitoringPreflightDto;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/** Preparation only: no timer registration, execution entry point, collection, or persistence. */
@Service
@Profile("db")
public class MonitoringCoordinator {
    private final MonitoringTargetService targets;
    public MonitoringCoordinator(MonitoringTargetService targets) { this.targets = targets; }
    public MonitoringPreflightDto prepare(int limit, MonitoringPreflightDto.Cursor cursor) { return targets.inspect(limit, cursor); }
}
