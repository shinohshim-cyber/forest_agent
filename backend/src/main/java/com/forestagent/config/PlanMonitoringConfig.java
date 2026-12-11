package com.forestagent.config;

import org.springframework.core.env.Environment;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PlanMonitoringConfig {
    public PlanMonitoringConfig(Environment env) {
        for (String key : new String[]{"forest.monitor.enabled", "forest.monitor.proposals-enabled"}) {
            String value = env.getProperty(key, "false");
            if (!"false".equalsIgnoreCase(value)) throw new IllegalArgumentException("Automatic monitoring/proposals are not approved");
        }
        if (env.containsProperty("forest.monitor.interval-ms")) throw new IllegalArgumentException("Monitoring interval is not approved");
    }
}
