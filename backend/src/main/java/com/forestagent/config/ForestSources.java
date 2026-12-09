package com.forestagent.config;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "forest.sources")
public class ForestSources {
    private Map<String, Mapping> mappings = Map.of();

    public Map<String, Mapping> getMappings() { return mappings; }
    public void setMappings(Map<String, Mapping> mappings) { this.mappings = mappings; }

    public record Mapping(Integer nx, Integer ny, String stationName, String speciesVersion,
            String mappingVersion, String sourceUrl) {
        public boolean hasEvidence() {
            return mappingVersion != null && !mappingVersion.isBlank()
                    && sourceUrl != null && sourceUrl.startsWith("https://");
        }
    }

    public Mapping forForest(Long id) { return mappings.get(id.toString()); }
}
