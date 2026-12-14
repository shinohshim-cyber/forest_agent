package com.forestagent.utils;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.forestagent.config.ObservationTrialRegistrationConfig;
import com.forestagent.exception.ApiFailure;
import com.forestagent.service.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.*;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

/** No context or DB connection without an explicit, separately approved operation and exact card hash. */
public final class ObservationTrialPlanRegistration {
    public static void main(String[] args) throws Exception {
        var mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        mapper.enable(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
        mapper.enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("databaseAccessAttempted", false); report.put("mutationsAttempted", false);
        report.put("monitoringEnabled", false); report.put("stage", "VALIDATING"); int exit = 0;
        try {
            if (args.length == 0) { report.put("status", "NOT_EXECUTED"); }
            else {
                if (args.length != 2 || !Set.of("--validate", "--register", "--cancel").contains(args[0])) throw ObservationTrialPolicy.invalid();
                Path card = Path.of(args[1]);
                if (Files.size(card) > 16384) throw ObservationTrialPolicy.invalid();
                byte[] bytes = Files.readAllBytes(card);
                JsonNode input = mapper.readTree(bytes);
                var command = args[0].equals("--cancel") ? null : ObservationTrialPolicy.command(input, Clock.systemUTC());
                long id = 0, version = 0; String reference = null;
                if (args[0].equals("--cancel")) {
                    ObservationTrialPolicy.exact(input, Set.of("id", "expectedVersion", "trialReference", "acknowledgeCancellation"));
                    if (!input.path("id").isTextual() || !input.path("expectedVersion").isTextual()
                            || !input.path("trialReference").isTextual() || !input.path("acknowledgeCancellation").isBoolean()
                            || !input.path("acknowledgeCancellation").booleanValue()) throw ObservationTrialPolicy.invalid();
                    id = RequestValues.id(input.path("id").textValue()); version = PlanPolicy.version(input.path("expectedVersion").textValue());
                    reference = ObservationTrialPolicy.reference(input.path("trialReference").textValue());
                }
                if (args[0].equals("--validate")) report.put("status", "VALIDATED_NO_DATABASE");
                else {
                    if (!"true".equals(System.getenv("FOREST_OBSERVATION_TRIAL_WRITES_ENABLED"))) throw new IllegalStateException("TRIAL_WRITE_APPROVAL_REQUIRED");
                    String approvedHash = System.getenv("FOREST_OBSERVATION_TRIAL_CARD_SHA256");
                    String actualHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
                    if (approvedHash == null || !approvedHash.matches("[a-fA-F0-9]{64}") || !actualHash.equalsIgnoreCase(approvedHash)) throw ObservationTrialPolicy.invalid();
                    requireEnvironment();
                    report.put("databaseAccessAttempted", true); report.put("stage", "CONNECTING");
                    try (var context = new SpringApplicationBuilder(ObservationTrialRegistrationConfig.class).web(WebApplicationType.NONE).run(
                            "--spring.profiles.active=db,observation-registration", "--spring.main.banner-mode=off", "--logging.level.root=OFF",
                            "--spring.jpa.hibernate.ddl-auto=validate", "--spring.sql.init.mode=never", "--forest.monitor.enabled=false",
                            "--forest.monitor.proposals-enabled=false", "--spring.datasource.hikari.connection-timeout=6000",
                            "--spring.datasource.url=jdbc:postgresql://svc.sel3.cloudtype.app:31579/forest_agent?sslmode=" + Objects.requireNonNullElse(System.getenv("DB_SSL_MODE"), "require") + "&connectTimeout=5&socketTimeout=10")) {
                        report.put("mutationsAttempted", true); report.put("stage", args[0].equals("--register") ? "REGISTERING" : "CANCELLING");
                        var store = context.getBean(ObservationTrialPlanStore.class);
                        report.put("result", command != null ? store.register(command) : store.cancel(id, version, reference));
                        report.put("status", "COMPLETED");
                    }
                }
            }
        } catch (Exception error) {
            report.put("status", "STOPPED"); report.put("errorClass", error.getClass().getSimpleName());
            report.put("code", error instanceof ApiFailure failure ? failure.getCode() : "TRIAL_OPERATION_NOT_COMPLETED"); exit = 1;
        }
        System.out.println(mapper.writeValueAsString(report));
        if (exit != 0) System.exit(exit);
    }
    private static void requireEnvironment() {
        if (!"svc.sel3.cloudtype.app".equals(System.getenv("DB_HOST")) || !"31579".equals(System.getenv("DB_PORT"))
                || !"forest_agent".equals(System.getenv("DB_NAME"))) throw ObservationTrialPolicy.invalid();
        for (String key : List.of("DB_USERNAME", "DB_PASSWORD")) if (Objects.requireNonNullElse(System.getenv(key), "").isBlank()) throw ObservationTrialPolicy.invalid();
        if (!Set.of("require", "verify-ca", "verify-full", "disable").contains(Objects.requireNonNullElse(System.getenv("DB_SSL_MODE"), "require"))) throw ObservationTrialPolicy.invalid();
        for (String key : List.of("FOREST_MONITOR_ENABLED", "FOREST_MONITOR_PROPOSALS_ENABLED", "FOREST_REPLAN_DEMO_ENABLED"))
            if (!"false".equalsIgnoreCase(Objects.requireNonNullElse(System.getenv(key), "false"))) throw ObservationTrialPolicy.invalid();
        if (System.getenv("FOREST_MONITOR_INTERVAL_MS") != null) throw ObservationTrialPolicy.invalid();
    }
}
