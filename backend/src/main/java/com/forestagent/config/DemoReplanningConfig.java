package com.forestagent.config;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.time.Instant;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
@Profile("db")
public class DemoReplanningConfig {
    public static final String SCENARIO = "sample-closure-20270710-v1";
    public static final String POLICY = "replan-sample-demo-v1";
    public static final String KIND = "SYNTHETIC_SCENARIO";
    public static final Instant START = Instant.parse("2027-07-10T03:00:00Z");
    public static final Instant END = Instant.parse("2027-07-10T04:00:00Z");
    public static final Instant ALTERNATIVE = Instant.parse("2027-07-10T02:00:00Z");
    private final boolean enabled;
    private final String digest;

    public DemoReplanningConfig(Environment env, ObjectMapper mapper) throws java.io.IOException {
        String value = env.getProperty("FOREST_REPLAN_DEMO_ENABLED", "false");
        if (!Set.of("true", "false").contains(value)) throw new IllegalArgumentException("Invalid demo activation");
        enabled = value.equals("true");
        if (enabled && (!"127.0.0.1".equals(env.getProperty("server.address"))
                || !"svc.sel3.cloudtype.app".equals(env.getProperty("DB_HOST"))
                || !"31579".equals(env.getProperty("DB_PORT")) || !"forest_agent".equals(env.getProperty("DB_NAME"))))
            throw new IllegalArgumentException("Demo requires approved private target");
        try (var stream = new ClassPathResource("demo_replan_scenario.json").getInputStream()) {
            JsonNode scenario = mapper.readTree(stream);
            JsonNode expected = mapper.readTree("""
                    {"scenarioId":"sample-closure-20270710-v1","policyVersion":"replan-sample-demo-v1",
                    "evidenceKind":"SYNTHETIC_SCENARIO","forestId":"900001","startAt":"2027-07-10T12:00:00+09:00",
                    "endAt":"2027-07-10T13:00:00+09:00","alternativeStartAt":"2027-07-10T11:00:00+09:00",
                    "alternativeEndAt":"2027-07-10T12:00:00+09:00","originalWeatherId":"900103",
                    "alternativeWeatherId":"900102","ttlHours":6}
                    """);
            if (!expected.equals(scenario)) throw new IllegalArgumentException("Unapproved demo scenario");
            digest = hash(scenario);
        }
    }
    public boolean enabled() { return enabled; }
    public String digest() { return digest; }
    public static String hash(JsonNode value) {
        try {
            var mapper = new ObjectMapper();
            return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(mapper.writeValueAsBytes(canonical(value))));
        } catch (java.security.NoSuchAlgorithmException | com.fasterxml.jackson.core.JsonProcessingException error) {
            throw new IllegalStateException("Demo fingerprint unavailable");
        }
    }
    private static JsonNode canonical(JsonNode value) {
        if (value.isObject()) {
            ObjectNode result = JsonNodeFactory.instance.objectNode();
            var keys = new ArrayList<String>(); value.fieldNames().forEachRemaining(keys::add); Collections.sort(keys);
            for (var key : keys) result.set(key, canonical(value.get(key)));
            return result;
        }
        if (value.isArray()) { ArrayNode result = JsonNodeFactory.instance.arrayNode(); value.forEach(v -> result.add(canonical(v))); return result; }
        return value;
    }
}
