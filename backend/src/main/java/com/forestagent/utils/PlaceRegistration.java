package com.forestagent.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/** Fixed SQL08 only; defaults to inspection. No arbitrary SQL, secret logging, or retries. */
public final class PlaceRegistration {
    private static final ObjectMapper JSON = com.fasterxml.jackson.databind.json.JsonMapper.builder()
            .enable(com.fasterxml.jackson.core.json.JsonWriteFeature.ESCAPE_NON_ASCII).build();
    private static final String FILE = "database/step11/08_insert_verified_places.sql";
    private static final String HASH = "d211b6cb52f2d03463d437ea36b51dc2cafaa88ac11deca229954c135ca23248";
    private static final List<String> TABLES = List.of("forests", "forest_species", "weather_forecasts",
            "air_quality", "phytoncide_models", "phytoncide_indices", "visit_scores", "chat_sessions",
            "chat_messages", "visit_plans", "plan_recommendations", "notifications", "agent_execution_logs");
    private PlaceRegistration() {}

    public static void main(String[] args) throws Exception {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("mutationsAttempted", false);
        report.put("file", FILE);
        int exit = 1;
        try {
            require(args.length == 2 && Set.of("--inspect-places", "--approved-two-places").contains(args[0]),
                    "EXPLICIT_MODE_REQUIRED");
            boolean apply = "--approved-two-places".equals(args[0]);
            require("svc.sel3.cloudtype.app".equals(System.getenv("DB_HOST"))
                    && "31579".equals(System.getenv("DB_PORT"))
                    && "forest_agent".equals(System.getenv("DB_NAME")), "TARGET_REJECTED");
            Path root = Path.of(args[1]).toRealPath();
            Path file = root.resolve(FILE).toRealPath();
            require(file.startsWith(root), "FILE_TARGET_REJECTED");
            byte[] bytes = Files.readAllBytes(file);
            require(HASH.equals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))),
                    "SQL_HASH_MISMATCH");
            report.put("verifiedSha256", HASH);
            Map<String, Long> before;
            try (Connection connection = connect()) {
                before = inspect(connection, report);
                report.put("beforeRowCounts", before);
                if (apply) {
                    require(before.get("forests") == 0, "FORESTS_NOT_EMPTY_INSPECT_ONLY");
                    connection.setReadOnly(false);
                    report.put("mutationsAttempted", true);
                    try (var statement = connection.createStatement()) {
                        statement.setQueryTimeout(35);
                        // Execute the approved file intact, including BEGIN/guards/LOCK/COMMIT.
                        boolean result = statement.execute(new String(bytes, StandardCharsets.UTF_8));
                        while (result || statement.getUpdateCount() != -1) {
                            if (result) statement.getResultSet().close();
                            result = statement.getMoreResults();
                        }
                        report.put("scriptCompleted", true);
                    } catch (Exception error) {
                        try (var rollback = connection.createStatement()) { rollback.execute("ROLLBACK"); }
                        catch (SQLException ignored) { /* Outcome must be inspected before any retry. */ }
                        throw error;
                    }
                }
            }
            // Verify from a fresh read-only connection; never infer commit success from RETURNING alone.
            try (Connection connection = connect()) {
                Map<String, Long> after = inspect(connection, report);
                report.put("afterRowCounts", after);
                if (apply) {
                    require(after.get("forests") == 2, "PLACE_COUNT_VERIFICATION_FAILED");
                    for (String table : TABLES) if (!"forests".equals(table)) {
                        require(before.get(table).equals(after.get(table)), "OTHER_ROW_COUNTS_CHANGED");
                    }
                }
                if (after.get("forests") >= 2) report.put("places", verifiedPlaces(connection));
            }
            report.put("status", apply ? "APPLIED_AND_VERIFIED" : "INSPECTED");
            exit = 0;
        } catch (Exception error) {
            report.put("status", "STOPPED");
            report.put("reason", error instanceof Rejected ? error.getMessage() : "EXECUTION_OR_VERIFICATION_FAILED");
            if (error instanceof SQLException sql && sql.getSQLState() != null
                    && sql.getSQLState().matches("[0-9A-Z]{5}")) report.put("sqlState", sql.getSQLState());
            report.put("nextAction", Boolean.TRUE.equals(report.get("mutationsAttempted"))
                    ? "INSPECT_BEFORE_ANY_RETRY" : "NO_MUTATION_ATTEMPTED");
        }
        report.put("checkedAt", Instant.now().toString());
        System.out.println(JSON.writeValueAsString(report));
        System.exit(exit);
    }

    private static Connection connect() throws Exception {
        String mode = System.getenv("DB_SSL_MODE");
        require(mode != null && Set.of("require", "verify-ca", "verify-full", "disable").contains(mode),
                "SSL_MODE_REJECTED");
        Properties properties = new Properties();
        for (String key : List.of("DB_USERNAME", "DB_PASSWORD")) {
            require(System.getenv(key) != null && !System.getenv(key).isBlank(), "CREDENTIALS_REQUIRED");
        }
        properties.setProperty("user", System.getenv("DB_USERNAME"));
        properties.setProperty("password", System.getenv("DB_PASSWORD"));
        properties.setProperty("sslmode", mode);
        properties.setProperty("connectTimeout", "5");
        properties.setProperty("socketTimeout", "40");
        String ca = System.getenv("DB_SSL_ROOT_CERT");
        if (ca != null && !ca.isBlank()) properties.setProperty("sslrootcert", ca);
        Connection connection = DriverManager.getConnection(
                "jdbc:postgresql://svc.sel3.cloudtype.app:31579/forest_agent", properties);
        connection.setReadOnly(true);
        return connection;
    }

    private static Map<String, Long> inspect(Connection connection, Map<String, Object> report) throws Exception {
        try (var statement = connection.createStatement()) {
            statement.setQueryTimeout(10);
            try (var result = statement.executeQuery("""
                    SELECT current_database(), current_setting('server_encoding'), current_setting('TimeZone'),
                      COALESCE((SELECT ssl FROM pg_stat_ssl WHERE pid=pg_backend_pid()),false),
                      (SELECT count(*) FROM pg_tables WHERE schemaname='public'),
                      (SELECT count(*) FROM public.phytoncide_models WHERE model_version='research-2021-v1' AND status='DRAFT')
                    """)) {
                result.next();
                require("forest_agent".equals(result.getString(1)) && "UTF8".equals(result.getString(2))
                        && "Asia/Seoul".equals(result.getString(3)) && result.getInt(5) == 13
                        && result.getInt(6) == 1 && ("disable".equals(System.getenv("DB_SSL_MODE")) || result.getBoolean(4)),
                        "PREFLIGHT_REJECTED");
                report.put("database", result.getString(1));
                report.put("ssl", result.getBoolean(4));
                report.put("draftModelConfirmed", true);
            }
            Map<String, Long> counts = new java.util.TreeMap<>();
            for (String table : TABLES) {
                try (var result = statement.executeQuery("SELECT count(*) FROM public." + table)) {
                    result.next();
                    counts.put(table, result.getLong(1));
                }
            }
            return counts;
        }
    }

    private static List<Map<String, Object>> verifiedPlaces(Connection connection) throws Exception {
        var places = new java.util.ArrayList<Map<String, Object>>();
        Set<String> names = new java.util.HashSet<>();
        try (var statement = connection.createStatement()) {
            statement.setQueryTimeout(10);
            try (var result = statement.executeQuery("""
                    SELECT id, name, address, latitude, longitude, is_sample, operating_info IS NULL,
                      source_updated_at IS NULL, source_url FROM public.forests WHERE NOT is_sample ORDER BY name
                    """)) {
                while (result.next()) {
                    String name = result.getString(2);
                    require(names.add(name), "DUPLICATE_PLACE_NAME");
                    boolean first = "광교산 산림욕장".equals(name);
                    require(first || "노적봉공원".equals(name), "PLACE_NAME_MISMATCH");
                    require((first ? "경기도 수원시 장안구 조원동 산32" : "경기도 안산시 상록구 성포동 산33번지")
                            .equals(result.getString(3)) && !result.getBoolean(6) && result.getBoolean(7) && result.getBoolean(8)
                            && Math.abs(result.getDouble(4) - (first ? 37.3014583 : 37.3203400252)) < 1e-10
                            && Math.abs(result.getDouble(5) - (first ? 127.0236043 : 126.8524196293)) < 1e-10
                            && (first
                                ? "https://data.gg.go.kr/portal/data/service/selectServicePage.do?infId=AEK78MSKB8I21H1AUJDP15191069&infSeq=3"
                                : "https://data.gg.go.kr/portal/data/service/selectServicePage.do?infId=4QS969262YM8X8SU2HT912679931&infSeq=1")
                                .equals(result.getString(9)), "PLACE_VALUES_MISMATCH");
                    places.add(Map.of("id", result.getString(1), "name", name,
                            "latitude", result.getDouble(4), "longitude", result.getDouble(5), "isSample", false));
                }
            }
        }
        require(places.size() == 2, "PLACE_COUNT_VERIFICATION_FAILED");
        return places;
    }

    private static void require(boolean condition, String reason) throws Rejected {
        if (!condition) throw new Rejected(reason);
    }
    private static final class Rejected extends Exception {
        private Rejected(String reason) { super(reason); }
    }
}
