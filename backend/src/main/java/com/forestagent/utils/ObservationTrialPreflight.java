package com.forestagent.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.forestagent.repository.PlanReadMapper;
import com.forestagent.service.ObservationTrialPolicy;
import java.sql.*;
import java.util.*;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/** Explicit preparation-C SELECT diagnostic. No context, locks, writes or external clients. */
public final class ObservationTrialPreflight {
    private static final String TRIAL_FILTER = "p.preferences->>'policyVersion'=? OR p.preferences->>'purpose'=? OR jsonb_exists(p.preferences,'trialReference')";
    private static void require(boolean value) { if (!value) throw new IllegalArgumentException("PREPARATION_NOT_READY"); }
    public static void main(String[] args) throws Exception {
        var report = new LinkedHashMap<String, Object>();
        report.put("databaseAccessAttempted", false); report.put("mutationsAttempted", false);
        report.put("externalCallsAttempted", false); report.put("monitoringEnabled", false);
        report.put("rollbackCompleted", false); report.put("connectionClosed", false);
        report.put("stage", "VALIDATING"); int exit = 0;
        try {
            if (args.length == 0) report.put("status", "NOT_EXECUTED");
            else {
                require(args.length == 1 && "--inspect".equals(args[0]));
                require("true".equals(System.getenv("FOREST_OBSERVATION_TRIAL_READ_ENABLED")));
                require("svc.sel3.cloudtype.app".equals(System.getenv("DB_HOST")) && "31579".equals(System.getenv("DB_PORT"))
                        && "forest_agent".equals(System.getenv("DB_NAME")));
                for (String key : List.of("DB_USERNAME", "DB_PASSWORD")) require(!Objects.requireNonNullElse(System.getenv(key), "").isBlank());
                for (String key : List.of("FOREST_MONITOR_ENABLED", "FOREST_MONITOR_PROPOSALS_ENABLED", "FOREST_REPLAN_DEMO_ENABLED"))
                    require("false".equalsIgnoreCase(Objects.requireNonNullElse(System.getenv(key), "false")));
                require(System.getenv("FOREST_MONITOR_INTERVAL_MS") == null && System.getenv("FOREST_OBSERVATION_TRIAL_WRITES_ENABLED") == null);
                String ssl = Objects.requireNonNullElse(System.getenv("DB_SSL_MODE"), "require");
                require(Set.of("require", "verify-ca", "verify-full", "disable").contains(ssl));
                report.put("approvedMappingMatches", mappingMatches()); require(Boolean.TRUE.equals(report.get("approvedMappingMatches")));
                Properties config = new Properties();
                config.setProperty("user", System.getenv("DB_USERNAME")); config.setProperty("password", System.getenv("DB_PASSWORD"));
                config.setProperty("sslmode", ssl); config.setProperty("connectTimeout", "5"); config.setProperty("socketTimeout", "10");
                String certificate = System.getenv("DB_SSL_ROOT_CERT");
                if (certificate != null && !certificate.isBlank()) config.setProperty("sslrootcert", certificate);
                report.put("stage", "CONNECTING"); report.put("databaseAccessAttempted", true);
                try {
                    try (var connection = DriverManager.getConnection("jdbc:postgresql://svc.sel3.cloudtype.app:31579/forest_agent", config)) {
                        connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
                        connection.setReadOnly(true); connection.setAutoCommit(false);
                        try {
                            var jdbc = new JdbcTemplate(new SingleConnectionDataSource(connection, true)); jdbc.setQueryTimeout(5);
                            report.put("stage", "READING");
                            String database = jdbc.queryForObject("SELECT current_database()", String.class);
                            String readOnly = jdbc.queryForObject("SELECT current_setting('transaction_read_only')", String.class);
                            require("forest_agent".equals(database) && "on".equals(readOnly));
                            report.put("database", database); report.put("readOnly", readOnly);
                            report.put("checkedAt", jdbc.queryForObject("SELECT transaction_timestamp()", Timestamp.class).toInstant());
                            report.put("transactionIsolation", "REPEATABLE_READ"); report.put("sslMode", ssl);
                            inspect(jdbc, report);
                        } finally { connection.rollback(); report.put("rollbackCompleted", true); }
                    }
                    report.put("connectionClosed", true); report.put("status", "INSPECTED_READ_ONLY"); report.put("stage", "COMPLETE");
                } finally { config.clear(); }
            }
        } catch (Exception error) {
            exit = 1; report.put("status", "STOPPED"); report.put("errorClass", error.getClass().getSimpleName());
            report.put("code", "PREPARATION_C_READ_NOT_COMPLETED");
            Throwable cause = error;
            while (cause != null) {
                if (cause instanceof SQLException sql) { report.put("sqlState", Objects.toString(sql.getSQLState(), "UNKNOWN")); break; }
                cause = cause.getCause();
            }
        }
        System.out.println(reportJson(report));
        if (exit != 0) System.exit(exit);
    }
    private static String reportJson(Map<String, Object> report) throws Exception {
        var factory = com.fasterxml.jackson.core.JsonFactory.builder()
                .enable(com.fasterxml.jackson.core.json.JsonWriteFeature.ESCAPE_NON_ASCII).build();
        return new ObjectMapper(factory).registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).writeValueAsString(report);
    }
    private static boolean mappingMatches() {
        var yaml = new YamlPropertiesFactoryBean(); yaml.setResources(new ClassPathResource("forest_sources.yml"));
        var p = Objects.requireNonNull(yaml.getObject()); String base = "forest.sources.mappings[1].";
        // Spring's YAML flattener preserves numeric map keys with dotted notation.
        if (!p.containsKey(base + "nx")) base = "forest.sources.mappings.1.";
        return "61".equals(p.getProperty(base + "nx")) && "121".equals(p.getProperty(base + "ny"))
                && "신풍동".equals(p.getProperty(base + "stationName"))
                && "public-env-20261209-v1".equals(p.getProperty(base + "mappingVersion"))
                && "https://www.data.go.kr/data/15084084/openapi.do".equals(p.getProperty(base + "sourceUrl"));
    }
    private static void inspect(JdbcTemplate jdbc, Map<String, Object> report) {
        Map<String, List<String>> columns = Map.of(
                "forests", List.of("id", "name", "is_sample"),
                "phytoncide_models", List.of("model_version", "status"),
                "visit_plans", List.of("id", "forest_id", "session_id", "start_at", "end_at", "status", "version", "preferences", "visit_score_id", "last_evaluated_at", "created_at", "updated_at"),
                "plan_recommendations", List.of("id", "plan_id"));
        for (var table : columns.entrySet()) {
            var found = jdbc.queryForList("SELECT column_name FROM information_schema.columns WHERE table_schema='public' AND table_name=?", String.class, table.getKey());
            require(found.containsAll(table.getValue()));
        }
        report.put("requiredColumnsPresent", true);
        Map<String, Boolean> privileges = new LinkedHashMap<>();
        for (String table : List.of("forests", "phytoncide_models", "visit_plans", "plan_recommendations"))
            privileges.put(table + "Select", jdbc.queryForObject("SELECT has_table_privilege(current_user,?, 'SELECT')", Boolean.class, "public." + table));
        privileges.put("visitPlansInsert", jdbc.queryForObject("SELECT has_table_privilege(current_user,'public.visit_plans','INSERT')", Boolean.class));
        privileges.put("visitPlansUpdate", jdbc.queryForObject("SELECT has_table_privilege(current_user,'public.visit_plans','UPDATE')", Boolean.class));
        privileges.put("identitySequencePresent", jdbc.queryForObject("SELECT pg_get_serial_sequence('public.visit_plans','id') IS NOT NULL", Boolean.class));
        privileges.put("identitySequenceUsageOrUpdate", jdbc.queryForObject("SELECT coalesce(has_sequence_privilege(current_user,pg_get_serial_sequence('public.visit_plans','id'),'USAGE') OR has_sequence_privilege(current_user,pg_get_serial_sequence('public.visit_plans','id'),'UPDATE'),false)", Boolean.class));
        report.put("privileges", privileges); require(privileges.values().stream().allMatch(Boolean.TRUE::equals));
        var forests = jdbc.queryForList("SELECT id::text,name,is_sample FROM public.forests WHERE id=1");
        require(forests.size() == 1 && Boolean.FALSE.equals(forests.getFirst().get("is_sample")));
        report.put("candidateForest", forests.getFirst());
        String model = jdbc.queryForObject("SELECT status FROM public.phytoncide_models WHERE model_version='research-2021-v1'", String.class);
        report.put("model", Map.of("version", "research-2021-v1", "status", model)); require("DRAFT".equals(model));
        var trials = jdbc.query(PlanReadMapper.SELECT + " WHERE " + TRIAL_FILTER + " ORDER BY p.id LIMIT 51", PlanReadMapper::read,
                ObservationTrialPolicy.VERSION, ObservationTrialPolicy.PURPOSE);
        require(trials.size() <= 50);
        long active = 0; Set<String> references = new HashSet<>();
        for (var plan : trials) {
            require(ObservationTrialPolicy.isTrial(plan));
            require(references.add(plan.trialReference()));
            if ("SCHEDULED".equals(plan.status())) active++;
        }
        long links = jdbc.queryForObject("SELECT count(*) FROM public.plan_recommendations r JOIN public.visit_plans p ON p.id=r.plan_id WHERE " + TRIAL_FILTER,
                Long.class, ObservationTrialPolicy.VERSION, ObservationTrialPolicy.PURPOSE);
        report.put("trialChecks", Map.of("matchedRows", trials.size(), "activeTrials", active, "duplicateReferences", 0, "proposalLinks", links));
        require(active <= 1 && links == 0);
        var periods = jdbc.query("SELECT id::text,version::text,start_at,end_at FROM public.visit_plans WHERE forest_id=1 AND status='SCHEDULED' ORDER BY start_at,id LIMIT 51",
                (rs, index) -> Map.of("id", rs.getString("id"), "version", rs.getString("version"), "startAt", rs.getTimestamp("start_at").toInstant(), "endAt", rs.getTimestamp("end_at").toInstant()));
        require(periods.size() <= 50); report.put("candidateActivePeriods", periods);
        report.put("registrationReadiness", active == 0 ? "READ_CHECKS_PASSED_WRITE_CARD_PENDING" : "ACTIVE_TRIAL_EXISTS_REVIEW_REQUIRED");
    }
}
