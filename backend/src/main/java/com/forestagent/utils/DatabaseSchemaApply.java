package com.forestagent.utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/** One-shot runner for the four explicitly approved files. No arbitrary SQL input or retry. */
public final class DatabaseSchemaApply {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final List<String> FILES = List.of("database/02_create_tables.sql",
            "database/03_create_indexes.sql", "database/04_insert_initial_data.sql",
            "database/step11/05_policy_constraints.sql");
    private static final List<String> HASHES = List.of(
            "128966f261628fa75f21a1fb059788a9c4f022008234d41c801d0873dcd48bd8",
            "e01e3e798b12b845641017c8dc0d1ff374c9713201172d6fb5e391bf672db43e",
            "634141d63c11694342d01ae38bea07569bb48acc69acc6c8a490dfed396e22ee",
            "8b334a269c9870604603d41cd57f33c31e4a028fe8f744689254026fa2d68334");
    private static final Set<String> TABLES = Set.of("forests", "forest_species", "weather_forecasts",
            "air_quality", "phytoncide_models", "phytoncide_indices", "visit_scores", "chat_sessions",
            "chat_messages", "visit_plans", "plan_recommendations", "notifications", "agent_execution_logs");
    private static final Set<String> INDEXES = Set.of("idx_weather_lookup", "idx_air_lookup",
            "idx_phytoncide_lookup", "idx_visit_score_lookup", "idx_plans_monitor",
            "idx_recommendations_plan", "idx_notifications_unread", "idx_chat_messages_session",
            "idx_agent_logs_plan", "uq_phytoncide_available_input");

    private DatabaseSchemaApply() {}

    public static void main(String[] args) throws Exception {
        Map<String, Object> report = new LinkedHashMap<>();
        List<String> completed = new ArrayList<>();
        report.put("completedFiles", completed);
        report.put("mutationsAttempted", false);
        int exit = 1;
        try {
            require(args.length == 2 && "--approved-step11-schema".equals(args[0]), "APPROVAL_REQUIRED");
            require("svc.sel3.cloudtype.app".equals(System.getenv("DB_HOST"))
                    && "31579".equals(System.getenv("DB_PORT"))
                    && "forest_agent".equals(System.getenv("DB_NAME")), "TARGET_REJECTED");
            String mode = System.getenv("DB_SSL_MODE");
            require(mode != null && Set.of("require", "verify-ca", "verify-full", "disable").contains(mode),
                    "SSL_MODE_REJECTED");
            Path root = Path.of(args[1]).toRealPath();
            List<String> scripts = new ArrayList<>();
            for (int i = 0; i < FILES.size(); i++) {
                Path file = root.resolve(FILES.get(i)).toRealPath();
                require(file.startsWith(root), "FILE_TARGET_REJECTED");
                byte[] bytes = Files.readAllBytes(file);
                require(HASHES.get(i).equals(HexFormat.of().formatHex(
                        MessageDigest.getInstance("SHA-256").digest(bytes))), "SQL_HASH_MISMATCH");
                scripts.add(new String(bytes, StandardCharsets.UTF_8));
            }
            report.put("verifiedHashes", HASHES);
            Properties properties = new Properties();
            for (String key : List.of("DB_USERNAME", "DB_PASSWORD")) {
                require(System.getenv(key) != null && !System.getenv(key).isBlank(), "CREDENTIALS_REQUIRED");
            }
            properties.setProperty("user", System.getenv("DB_USERNAME"));
            properties.setProperty("password", System.getenv("DB_PASSWORD"));
            properties.setProperty("sslmode", mode);
            properties.setProperty("connectTimeout", "5");
            properties.setProperty("socketTimeout", "65");
            String ca = System.getenv("DB_SSL_ROOT_CERT");
            if (ca != null && !ca.isBlank()) properties.setProperty("sslrootcert", ca);
            try (Connection connection = DriverManager.getConnection(
                    "jdbc:postgresql://svc.sel3.cloudtype.app:31579/forest_agent", properties)) {
                try (Statement statement = connection.createStatement()) {
                    statement.setQueryTimeout(60);
                    JsonNode before = query(statement, """
                            SELECT json_build_object(
                              'database', current_database(), 'encoding', current_setting('server_encoding'),
                              'timezone', current_setting('TimeZone'),
                              'owner', (SELECT pg_get_userbyid(datdba)=current_user FROM pg_database
                                WHERE datname=current_database()),
                              'ssl', COALESCE((SELECT ssl FROM pg_stat_ssl WHERE pid=pg_backend_pid()),false),
                              'userRelations', (SELECT count(*) FROM pg_class c
                                JOIN pg_namespace n ON n.oid=c.relnamespace
                                WHERE n.nspname NOT IN ('pg_catalog','information_schema')
                                AND n.nspname NOT LIKE 'pg_%' AND c.relkind IN ('r','p','S','v','m','f')))
                            """);
                    report.put("before", before);
                    require("forest_agent".equals(before.path("database").asText())
                            && "UTF8".equals(before.path("encoding").asText())
                            && "Asia/Seoul".equals(before.path("timezone").asText())
                            && before.path("owner").asBoolean()
                            && before.path("userRelations").asInt(-1) == 0
                            && ("disable".equals(mode) || before.path("ssl").asBoolean()), "PREFLIGHT_REJECTED");
                    statement.execute("SET search_path = public");
                    statement.execute("SET lock_timeout = '5s'");
                    statement.execute("SET statement_timeout = '60s'");
                    for (int i = 0; i < FILES.size(); i++) {
                        report.put("attemptedFile", FILES.get(i));
                        report.put("mutationsAttempted", true);
                        // The pgJDBC parser handles dollar-quoted DO bodies; never split on semicolons.
                        boolean result = statement.execute(scripts.get(i));
                        while (result || statement.getUpdateCount() != -1) {
                            if (result) statement.getResultSet().close();
                            result = statement.getMoreResults();
                        }
                        completed.add(FILES.get(i));
                    }
                    report.put("after", verify(connection, statement, scripts.get(2)));
                    report.put("status", "APPLIED_AND_VERIFIED");
                    exit = 0;
                } catch (Exception error) {
                    // A failed file can leave an aborted transaction. Never retry or undo completed files.
                    try (Statement rollback = connection.createStatement()) { rollback.execute("ROLLBACK"); }
                    catch (SQLException ignored) { /* Report uncertain current file; no destructive cleanup. */ }
                    throw error;
                }
            }
        } catch (Exception error) {
            report.put("status", "STOPPED");
            report.put("reason", error instanceof Rejected ? error.getMessage() : "EXECUTION_OR_VERIFICATION_FAILED");
            if (error instanceof SQLException sql && sql.getSQLState() != null
                    && sql.getSQLState().matches("[0-9A-Z]{5}")) report.put("sqlState", sql.getSQLState());
            report.put("currentFileOutcome", Boolean.TRUE.equals(report.get("mutationsAttempted"))
                    ? "INSPECT_BEFORE_ANY_RETRY" : "NOT_ATTEMPTED");
        }
        report.put("checkedAt", Instant.now().toString());
        System.out.println(JSON.writeValueAsString(report));
        System.exit(exit);
    }

    private static JsonNode verify(Connection connection, Statement statement, String seed) throws Exception {
        JsonNode metadata = query(statement, """
                SELECT json_build_object(
                  'tableNames', (SELECT json_agg(tablename ORDER BY tablename) FROM pg_tables WHERE schemaname='public'),
                  'indexNames', (SELECT json_agg(indexname ORDER BY indexname) FROM pg_indexes WHERE schemaname='public'),
                  'primaryKeyCount', (SELECT count(*) FROM pg_constraint WHERE connamespace='public'::regnamespace AND contype='p'),
                  'foreignKeyCount', (SELECT count(*) FROM pg_constraint WHERE connamespace='public'::regnamespace AND contype='f'),
                  'checkCount', (SELECT count(*) FROM pg_constraint WHERE connamespace='public'::regnamespace AND contype='c'),
                  'unsafeConstraint', (SELECT pg_get_constraintdef(oid) FROM pg_constraint
                    WHERE connamespace='public'::regnamespace AND conname='ck_visit_scores_unsafe_null'),
                  'sampleColumn', (SELECT json_build_object('type',data_type,'nullable',is_nullable,'default',column_default)
                    FROM information_schema.columns WHERE table_schema='public' AND table_name='chat_sessions' AND column_name='is_sample'),
                  'versionColumnType', (SELECT data_type FROM information_schema.columns
                    WHERE table_schema='public' AND table_name='visit_plans' AND column_name='version'))
                """);
        Set<String> tables = new java.util.HashSet<>();
        metadata.path("tableNames").forEach(value -> tables.add(value.asText()));
        Set<String> indexes = new java.util.HashSet<>();
        metadata.path("indexNames").forEach(value -> indexes.add(value.asText()));
        require(TABLES.equals(tables) && indexes.containsAll(INDEXES)
                && metadata.path("primaryKeyCount").asInt() == 13
                && metadata.path("unsafeConstraint").asText().contains("score IS NULL")
                && "boolean".equals(metadata.path("sampleColumn").path("type").asText())
                && "NO".equals(metadata.path("sampleColumn").path("nullable").asText())
                && "false".equals(metadata.path("sampleColumn").path("default").asText())
                && "bigint".equals(metadata.path("versionColumnType").asText()), "SCHEMA_VERIFICATION_FAILED");
        int start = seed.indexOf("'{\"conifer\"") + 1;
        int end = seed.indexOf("'::jsonb", start);
        require(start > 0 && end > start, "MODEL_CONFIGURATION_READ_FAILED");
        boolean modelMatches;
        try (var prepared = connection.prepareStatement("""
                SELECT count(*)=1 AND bool_and(model_version='research-2021-v1' AND status='DRAFT'
                  AND source_url='https://doi.org/10.5668/JEHS.2021.47.6.548'
                  AND configuration=?::jsonb) FROM public.phytoncide_models
                """)) {
            prepared.setString(1, seed.substring(start, end));
            try (var result = prepared.executeQuery()) { result.next(); modelMatches = result.getBoolean(1); }
        }
        require(modelMatches, "MODEL_VERIFICATION_FAILED");
        Map<String, Long> rows = new java.util.TreeMap<>();
        for (String table : TABLES) {
            try (var result = statement.executeQuery("SELECT count(*) FROM public." + table)) {
                result.next();
                long count = result.getLong(1);
                rows.put(table, count);
                require(count == ("phytoncide_models".equals(table) ? 1 : 0), "ROW_COUNT_VERIFICATION_FAILED");
            }
        }
        var result = JSON.createObjectNode();
        result.set("metadata", metadata);
        result.set("rowCounts", JSON.valueToTree(rows));
        result.put("modelMatchesApprovedConfiguration", modelMatches);
        return result;
    }

    private static JsonNode query(Statement statement, String sql) throws Exception {
        try (var result = statement.executeQuery(sql)) { result.next(); return JSON.readTree(result.getString(1)); }
    }

    private static void require(boolean condition, String reason) throws Rejected {
        if (!condition) throw new Rejected(reason);
    }

    private static final class Rejected extends Exception {
        private Rejected(String reason) { super(reason); }
    }
}
