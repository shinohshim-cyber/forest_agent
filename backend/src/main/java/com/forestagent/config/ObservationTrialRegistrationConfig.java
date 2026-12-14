package com.forestagent.config;

import com.forestagent.service.ObservationTrialPlanStore;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
@Profile("observation-registration")
@EnableAutoConfiguration(exclude = JpaRepositoriesAutoConfiguration.class)
@EntityScan("com.forestagent.model")
@EnableConfigurationProperties(ForestSources.class)
public class ObservationTrialRegistrationConfig {
    @Bean
    public ObservationTrialPlanStore observationTrialPlanStore(JdbcTemplate jdbc, ForestSources sources) {
        return new ObservationTrialPlanStore(jdbc, sources);
    }
}
