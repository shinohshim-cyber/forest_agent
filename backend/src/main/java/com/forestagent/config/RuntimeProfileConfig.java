package com.forestagent.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

@Configuration
public class RuntimeProfileConfig {
    public RuntimeProfileConfig(Environment environment) {
        boolean bootstrap = environment.acceptsProfiles(Profiles.of("bootstrap"));
        boolean database = environment.acceptsProfiles(Profiles.of("db"));
        if (bootstrap == database) {
            throw new IllegalArgumentException("Activate exactly one profile: bootstrap or db");
        }
    }
}
