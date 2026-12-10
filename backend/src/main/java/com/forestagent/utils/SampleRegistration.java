package com.forestagent.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.*;
import java.time.Instant;
import java.util.*;

/** Explicit, hash-pinned SQL09 only. Inspection never invokes the mutation branch. */
public final class SampleRegistration {
    private static final String FILE = "database/step12/09_insert_sample_analysis_fixture.sql";
    private static final String HASH = "13fa04627ea7179f027cadeabdbecc01190f465af4681751749fee46ff1f2b7e";
    private static final List<String> TABLES = List.of("forests", "forest_species", "weather_forecasts", "air_quality",
            "phytoncide_models", "phytoncide_indices", "visit_scores", "chat_sessions", "chat_messages",
            "visit_plans", "plan_recommendations", "notifications", "agent_execution_logs");
    private static final Map<String, Long> DELTA = Map.of("forests", 1L, "forest_species", 2L, "weather_forecasts", 3L, "air_quality", 1L);
    private SampleRegistration() {}

    public static void main(String[] args) throws Exception {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("file", FILE); report.put("mutationsAttempted", false);
        int exit = 1;
        try {
            require(args.length == 2 && Set.of("--inspect-sample", "--approved-sample-v1").contains(args[0]), "EXPLICIT_MODE_REQUIRED");
            boolean apply = args[0].equals("--approved-sample-v1");
            require("svc.sel3.cloudtype.app".equals(System.getenv("DB_HOST")) && "31579".equals(System.getenv("DB_PORT"))
                    && "forest_agent".equals(System.getenv("DB_NAME")), "TARGET_REJECTED");
            Path root = Path.of(args[1]).toRealPath();
            Path file = root.resolve(FILE).toRealPath();
            require(file.startsWith(root), "FILE_REJECTED");
            byte[] bytes = Files.readAllBytes(file);
            require(HASH.equals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))), "SQL_HASH_MISMATCH");
            report.put("verifiedSha256", HASH);
            Map<String, Long> before, realBefore;
            String modelBefore;
            try (Connection connection = connect()) {
                inspectTarget(connection, report);
                before = counts(connection, false); realBefore = counts(connection, true); modelBefore = modelSignature(connection);
                Map<String, Long> samples = sampleCounts(connection);
                report.put("beforeRowCounts", before); report.put("beforeSampleCounts", samples);
                if (apply) {
                    require(samples.values().stream().allMatch(count -> count == 0), "SAMPLE_DATA_ALREADY_PRESENT");
                    require(number(connection, """
                            SELECT (SELECT count(*) FROM public.forests WHERE id=900001)
                             +(SELECT count(*) FROM public.forest_species WHERE id IN (900301,900302))
                             +(SELECT count(*) FROM public.weather_forecasts WHERE id IN (900101,900102,900103))
                             +(SELECT count(*) FROM public.air_quality WHERE id=900201)
                            """) == 0, "RESERVED_IDS_OCCUPIED");
                    require(realBefore.get("forests") == 2 && before.get("phytoncide_models") == 1, "BASELINE_CHANGED");
                    require(number(connection, """
                            SELECT count(*) FROM (VALUES ('forests'),('forest_species'),('weather_forecasts'),('air_quality')) t(name)
                            WHERE has_table_privilege(current_user,'public.'||t.name,'INSERT')
                            """) == 4, "INSERT_PERMISSION_REQUIRED");
                    connection.setReadOnly(false);
                    report.put("mutationsAttempted", true);
                    try (Statement statement = connection.createStatement()) {
                        statement.setQueryTimeout(35);
                        boolean result = statement.execute(new String(bytes, StandardCharsets.UTF_8));
                        while (result || statement.getUpdateCount() != -1) {
                            if (result) statement.getResultSet().close();
                            result = statement.getMoreResults();
                        }
                        report.put("scriptCompleted", true);
                    } catch (Exception error) {
                        try (Statement rollback = connection.createStatement()) { rollback.execute("ROLLBACK"); }
                        catch (SQLException ignored) { /* Inspect outcome before any retry. */ }
                        throw error;
                    }
                }
            }
            try (Connection connection = connect()) {
                inspectTarget(connection, report);
                Map<String, Long> after = counts(connection, false), samples = sampleCounts(connection);
                report.put("afterRowCounts", after); report.put("afterSampleCounts", samples);
                require(modelBefore.equals(modelSignature(connection)), "MODEL_CHANGED");
                require(realBefore.equals(counts(connection, true)), "REAL_SOURCE_ROWS_CHANGED");
                if (apply) for (String table : TABLES) {
                    require(after.get(table) == before.get(table) + DELTA.getOrDefault(table, 0L), "ROW_DELTA_MISMATCH");
                }
                boolean empty = samples.values().stream().allMatch(count -> count == 0);
                if (!empty) { verifySampleValues(connection); report.put("sampleValuesVerified", true); }
                require(!apply || !empty, "SAMPLE_POSTCHECK_EMPTY");
                report.put("status", apply ? "APPLIED_AND_VERIFIED" : empty ? "INSPECTED_EMPTY" : "INSPECTED_REGISTERED");
                report.put("realSourceRowsUnchanged", true); report.put("modelUnchanged", true);
            }
            exit = 0;
        } catch (Exception error) {
            report.put("status", "STOPPED"); report.put("reason", error instanceof Rejected ? error.getMessage() : "EXECUTION_OR_VERIFICATION_FAILED");
            if (error instanceof SQLException sql && sql.getSQLState() != null && sql.getSQLState().matches("[0-9A-Z]{5}")) report.put("sqlState", sql.getSQLState());
            report.put("nextAction", Boolean.TRUE.equals(report.get("mutationsAttempted")) ? "INSPECT_BEFORE_ANY_RETRY" : "NO_MUTATION_ATTEMPTED");
        }
        report.put("checkedAt", Instant.now().toString());
        System.out.println(new ObjectMapper().writeValueAsString(report));
        System.exit(exit);
    }

    private static Connection connect() throws Exception {
        String mode = System.getenv("DB_SSL_MODE");
        require(mode != null && Set.of("require", "verify-ca", "verify-full", "disable").contains(mode), "SSL_MODE_REJECTED");
        Properties config = new Properties();
        for (String name : List.of("DB_USERNAME", "DB_PASSWORD")) require(System.getenv(name) != null && !System.getenv(name).isBlank(), "CREDENTIALS_REQUIRED");
        config.setProperty("user", System.getenv("DB_USERNAME")); config.setProperty("password", System.getenv("DB_PASSWORD"));
        config.setProperty("sslmode", mode); config.setProperty("connectTimeout", "5"); config.setProperty("socketTimeout", "40");
        String ca = System.getenv("DB_SSL_ROOT_CERT");
        if (ca != null && !ca.isBlank()) config.setProperty("sslrootcert", ca);
        Connection connection = DriverManager.getConnection("jdbc:postgresql://svc.sel3.cloudtype.app:31579/forest_agent", config);
        connection.setReadOnly(true);
        return connection;
    }

    private static void inspectTarget(Connection connection, Map<String, Object> report) throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.setQueryTimeout(10);
            try (ResultSet row = statement.executeQuery("""
                    SELECT current_database(),current_setting('server_encoding'),current_setting('TimeZone'),
                    coalesce((SELECT ssl FROM pg_stat_ssl WHERE pid=pg_backend_pid()),false),
                    (SELECT count(*) FROM pg_tables WHERE schemaname='public'),
                    (SELECT count(*) FROM public.phytoncide_models WHERE model_version='research-2021-v1' AND status='DRAFT'),
                    (SELECT count(*) FROM public.forests WHERE id IN (1,2) AND NOT is_sample)
                    """)) {
                row.next();
                require(row.getString(1).equals("forest_agent") && row.getString(2).equals("UTF8") && row.getString(3).equals("Asia/Seoul")
                        && row.getInt(5) == 13 && row.getInt(6) == 1 && row.getInt(7) == 2
                        && (System.getenv("DB_SSL_MODE").equals("disable") || row.getBoolean(4)), "PREFLIGHT_REJECTED");
                report.put("database", row.getString(1)); report.put("ssl", row.getBoolean(4)); report.put("draftModelConfirmed", true);
            }
        }
    }

    private static Map<String, Long> counts(Connection connection, boolean realOnly) throws SQLException {
        Map<String, Long> result = new TreeMap<>();
        for (String table : TABLES) {
            if (realOnly && !DELTA.containsKey(table)) continue;
            String predicate = !realOnly ? "" : table.equals("forest_species")
                    ? " WHERE forest_id IN (SELECT id FROM public.forests WHERE NOT is_sample)" : " WHERE NOT is_sample";
            result.put(table, number(connection, "SELECT count(*) FROM public." + table + predicate));
        }
        return result;
    }

    private static Map<String, Long> sampleCounts(Connection connection) throws SQLException {
        Map<String, Long> result = new TreeMap<>();
        for (String table : DELTA.keySet()) {
            String predicate = table.equals("forest_species") ? "forest_id IN (SELECT id FROM public.forests WHERE is_sample)" : "is_sample";
            result.put(table, number(connection, "SELECT count(*) FROM public." + table + " WHERE " + predicate));
        }
        return result;
    }

    private static String modelSignature(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet row = statement.executeQuery(
                "SELECT md5(configuration::text||status||source_url) FROM public.phytoncide_models WHERE model_version='research-2021-v1'")) {
            row.next(); return row.getString(1);
        }
    }

    private static void verifySampleValues(Connection connection) throws Exception {
        require(sampleCounts(connection).equals(DELTA), "SAMPLE_COUNTS_MISMATCH");
        require(number(connection, """
                SELECT count(*) FROM public.forests WHERE id=900001 AND name='[샘플] 연구 엔진 시연 산림'
                AND address='가상 위치 / 실제 방문 대상 아님' AND latitude=37 AND longitude=127
                AND operating_info IS NULL AND source_updated_at IS NULL AND is_sample
                AND source_url='https://github.com/shinohshim-cyber/forest_agent'
                """) == 1, "SAMPLE_FOREST_MISMATCH");
        require(number(connection, """
                SELECT count(*) FROM public.forest_species WHERE forest_id=900001 AND analysis_radius_m=500
                AND dataset_version='step12-sample-v1' AND source_url='https://github.com/shinohshim-cyber/forest_agent'
                AND ((id=900301 AND species_name='SAMPLE_CONIFER_AREA' AND forest_type='CONIFER' AND area_ratio=0.7)
                OR (id=900302 AND species_name='SAMPLE_BROADLEAF_AREA' AND forest_type='BROADLEAF' AND area_ratio=0.3))
                """) == 2, "SAMPLE_SPECIES_MISMATCH");
        require(number(connection, """
                SELECT count(*) FROM public.weather_forecasts WHERE id BETWEEN 900101 AND 900103 AND forest_id=900001
                AND issued_at='2027-07-10T02:00:00+09:00'::timestamptz AND fetched_at='2027-07-10T02:10:00+09:00'::timestamptz
                AND valid_at='2027-07-10T10:00:00+09:00'::timestamptz+(id-900101)*interval '1 hour'
                AND temperature_c=25+(id-900101) AND humidity_pct=65 AND wind_mps=1 AND rain_mm=0
                AND rain_probability_pct=10*(id-900100) AND source='SAMPLE_MANUAL_FIXTURE'
                AND location_code='SAMPLE_NOT_PROVIDER_GRID' AND is_sample
                AND raw_data='{"synthetic":true,"fixtureVersion":"step12-sample-v1","notProviderData":true}'::jsonb
                """) == 3, "SAMPLE_WEATHER_MISMATCH");
        require(number(connection, """
                SELECT count(*) FROM public.air_quality WHERE id=900201 AND forest_id=900001
                AND station_name='SAMPLE_NOT_A_REAL_STATION' AND observed_at='2027-07-10T09:00:00+09:00'::timestamptz
                AND fetched_at='2027-07-10T09:05:00+09:00'::timestamptz AND pm10=20 AND pm25=10
                AND source='SAMPLE_MANUAL_FIXTURE' AND is_sample
                """) == 1, "SAMPLE_AIR_MISMATCH");
    }

    private static long number(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.setQueryTimeout(10);
            try (ResultSet row = statement.executeQuery(sql)) { row.next(); return row.getLong(1); }
        }
    }
    private static void require(boolean condition, String code) throws Rejected { if (!condition) throw new Rejected(code); }
    private static final class Rejected extends Exception { private Rejected(String code) { super(code); } }
}
