package com.forestagent.config;

import com.forestagent.service.MonitoringBudget;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import org.springframework.core.env.Environment;

/** No operational defaults. An enabled configuration is a separate, explicit R2 input. */
public record MonitoringSettings(boolean enabled, Instant startsAt, Instant endsAt, Duration initialDelay,
        Duration interval, int maxCycles, Set<Long> planIds, MonitoringBudget.Limits cycle,
        int trialHttp, int weatherHttp, int airHttp, int weatherCycleHttp, int airCycleHttp, int trialSnapshots, int trialAnalyses, int trialLogs,
        Path workspace) {
    public static MonitoringSettings disabled() {
        return new MonitoringSettings(false, null, null, null, null, 0, Set.of(), null, 0, 0, 0, 0, 0, 0, 0, 0, null);
    }
    public MonitoringSettings {
        planIds = Set.copyOf(planIds);
        if (enabled && (startsAt == null || endsAt == null || !startsAt.isBefore(endsAt)
                || !startsAt.atZone(ZoneId.of("Asia/Seoul")).toLocalDate().equals(endsAt.atZone(ZoneId.of("Asia/Seoul")).toLocalDate())
                || initialDelay == null || initialDelay.isNegative() || initialDelay.isZero()
                || interval == null || interval.isNegative() || interval.isZero()
                || maxCycles < 1 || maxCycles > 100 || planIds.isEmpty() || planIds.size() > 100
                || planIds.stream().anyMatch(id -> id == null || id < 1) || cycle == null
                || trialHttp < 1 || weatherHttp < 1 || airHttp < 1
                || weatherHttp > trialHttp || airHttp > trialHttp
                || weatherCycleHttp < 1 || airCycleHttp < 1 || weatherCycleHttp > weatherHttp || airCycleHttp > airHttp
                || trialSnapshots < 1 || trialAnalyses < 1 || trialLogs < 1 || workspace == null))
            throw new IllegalArgumentException("Invalid monitoring trial settings");
    }
    public static MonitoringSettings read(Environment env) {
        if (!"false".equalsIgnoreCase(env.getProperty("forest.monitor.proposals-enabled", "false")))
            throw new IllegalArgumentException("Automatic proposals are not approved");
        String enabled = env.getProperty("forest.monitor.enabled", "false");
        if (!Set.of("true", "false").contains(enabled.toLowerCase(Locale.ROOT))) throw invalid();
        if (!Boolean.parseBoolean(enabled)) {
            // Retain the former inactive-mode rejection of a supplied interval.
            if (env.containsProperty("forest.monitor.interval-ms")) throw new IllegalArgumentException("Monitoring interval is not approved while disabled");
            return disabled();
        }
        if (!Arrays.asList(env.getActiveProfiles()).contains("db")
                || Arrays.asList(env.getActiveProfiles()).contains("bootstrap")
                || !"127.0.0.1".equals(env.getProperty("server.address"))
                || !"svc.sel3.cloudtype.app".equals(env.getProperty("DB_HOST"))
                || !"31579".equals(env.getProperty("DB_PORT")) || !"forest_agent".equals(env.getProperty("DB_NAME"))
                || !"validate".equals(env.getProperty("spring.jpa.hibernate.ddl-auto"))
                || !"false".equalsIgnoreCase(env.getProperty("forest.replan.demo-enabled", "false"))
                || !"false".equalsIgnoreCase(env.getProperty("FOREST_REPLAN_DEMO_ENABLED", "false"))) throw invalid();
        String reference = required(env, "approval-reference");
        if (!reference.matches("[A-Za-z0-9_-]{1,80}")) throw invalid();
        for (String key : List.of("INTERNAL_API_TOKEN", "KMA_API_KEY", "AIRKOREA_API_KEY"))
            if (env.getProperty(key, "").isBlank()) throw invalid();
        if (!"10".equals(env.getProperty("WEATHER_PUBLICATION_DELAY_MINUTES"))
                || !"240".equals(env.getProperty("WEATHER_MAX_AGE_MINUTES"))
                || !"120".equals(env.getProperty("AIR_MAX_AGE_MINUTES"))) throw invalid();
        try {
            Instant start = OffsetDateTime.parse(required(env, "starts-at")).toInstant();
            Instant end = OffsetDateTime.parse(required(env, "ends-at")).toInstant();
            if (!start.isAfter(Instant.now())
                    || !start.atZone(ZoneId.of("Asia/Seoul")).toLocalDate().equals(LocalDate.now(ZoneId.of("Asia/Seoul")))) throw invalid();
            var ids = new LinkedHashSet<Long>();
            for (String id : required(env, "plan-ids").split(",", -1)) {
                if (!id.matches("[1-9][0-9]{0,18}") || !ids.add(Long.parseLong(id))) throw invalid();
            }
            int weather = positive(env, "weather-http-attempts-trial");
            int air = positive(env, "air-http-attempts-trial");
            if (weather > positive(env, "weather-daily-remaining") || air > positive(env, "air-daily-remaining")) throw invalid();
            Path workspace = Path.of(required(env, "workspace")).normalize();
            if (!workspace.isAbsolute() || !java.nio.file.Files.isRegularFile(workspace.resolve("AGENTS.md"))
                    || !java.nio.file.Files.isDirectory(workspace.resolve(".git"))) throw invalid();
            return new MonitoringSettings(true, start, end, millis(env, "initial-delay-ms"), millis(env, "interval-ms"),
                    positive(env, "max-cycles"), ids,
                    new MonitoringBudget.Limits(positive(env, "targets-per-cycle"), millis(env, "cycle-ms"), millis(env, "plan-ms"),
                            millis(env, "storage-reserve-ms"), positive(env, "http-attempts-cycle"), positive(env, "snapshot-rows-cycle"),
                            positive(env, "analysis-rows-cycle"), positive(env, "log-rows-cycle")),
                    positive(env, "http-attempts-trial"), weather, air, positive(env, "weather-http-attempts-cycle"),
                    positive(env, "air-http-attempts-cycle"), positive(env, "snapshot-rows-trial"),
                    positive(env, "analysis-rows-trial"), positive(env, "log-rows-trial"), workspace);
        } catch (RuntimeException error) { throw invalid(); }
    }
    private static String required(Environment env, String name) {
        String value = env.getProperty("forest.monitor." + name);
        if (value == null || value.isBlank()) throw invalid(); return value;
    }
    private static int positive(Environment env, String name) {
        int value = Integer.parseInt(required(env, name)); if (value < 1) throw invalid(); return value;
    }
    private static Duration millis(Environment env, String name) {
        long value = Long.parseLong(required(env, name));
        if (value < 1 || value > Duration.ofHours(24).toMillis()) throw invalid(); return Duration.ofMillis(value);
    }
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("Monitoring requires complete explicit R2 settings; values withheld"); }
}
