package com.forestagent.config;

import org.springframework.core.env.Environment;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PlanMonitoringConfig {
    private final MonitoringSettings settings;
    public PlanMonitoringConfig(Environment env) {
        settings = MonitoringSettings.read(env);
    }
    @org.springframework.context.annotation.Bean
    public com.forestagent.service.MonitoringTrial monitoringTrial() {
        var trial = new com.forestagent.service.MonitoringTrial(settings, java.time.Clock.systemUTC(),
                () -> settings.enabled() && java.nio.file.Files.exists(settings.workspace().resolve(".runtime/monitoring/STOP")));
        MonitoringExecutionGate.bind(trial::allowed); return trial;
    }
    @jakarta.annotation.PreDestroy
    public void close() { MonitoringExecutionGate.reset(); }
}
