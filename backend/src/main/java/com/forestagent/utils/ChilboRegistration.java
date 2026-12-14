package com.forestagent.utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Standalone SQL10 maintenance CLI. Default preview never reads DB environment or opens JDBC. */
public final class ChilboRegistration {
    private static final ObjectMapper JSON = JsonMapper.builder()
            .enable(com.fasterxml.jackson.core.json.JsonWriteFeature.ESCAPE_NON_ASCII).build();
    private static final String FILE = "database/place_registration/10_insert_chilbo_representative_point.sql";
    private static final String HASH = "fadc7c893ff7f470d3865262431c305962ca49dd0838cdf05bde6c8e4862cb02";
    private static final String SOURCE = "https://www.google.com/maps/d/viewer?mid=1JMjjwovscyIrdd_oKKLZ9YQMtgJA254&usp=sharing";
    private static final Set<String> MODES = Set.of("--preview", "--inspect-chilbo", "--apply-approved-chilbo-sql10");
    private static final Set<Long> PRESERVED_IDS = Set.of(1L, 2L, 900001L);
    private static final Map<String, String> COLUMN_TYPES = Map.of(
            "id", "int8", "name", "text", "address", "text", "latitude", "float8", "longitude", "float8",
            "operating_info", "jsonb", "source_url", "text", "source_updated_at", "timestamptz",
            "is_sample", "bool", "created_at", "timestamptz");
    private static final Set<String> REQUIRED_COLUMNS = Set.of(
            "id", "name", "latitude", "longitude", "source_url", "is_sample", "created_at");

    private ChilboRegistration() {}

    public static void main(String[] args) throws Exception {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("file", FILE);
        report.put("credentialsRead", false);
        report.put("connectionAttempted", false);
        report.put("mutationsAttempted", false);
        report.put("commitAttempted", false);
        report.put("commitAcknowledged", false);
        report.put("applicationStarted", false);
        report.put("monitoringStarted", false);
        int exit = 1;
        try {
            require(args.length <= 2, "ARGUMENTS_REJECTED");
            String mode = args.length == 0 ? "--preview" : args[0];
            require(MODES.contains(mode), "MODE_REJECTED");
            report.put("mode", mode);
            Path root = Path.of(args.length < 2 ? "." : args[1]).toRealPath();
            String body = verifiedBody(root);
            report.put("verifiedSha256", HASH);
            if ("--preview".equals(mode)) {
                report.put("status", "PREVIEW_VERIFIED");
                report.put("proposedName", "칠보산");
                report.put("latitude", "37.260598");
                report.put("longitude", "126.932081");
                report.put("newPlaceRows", 1);
                report.put("address", null);
                report.put("operatingInfo", null);
                report.put("sourceUpdatedAt", null);
                report.put("databaseSyntaxVerified", false);
            } else {
                report.put("credentialsRead", true);
                Properties properties = connectionProperties();
                Logger.getLogger("org.postgresql").setLevel(Level.OFF);
                if ("--inspect-chilbo".equals(mode)) {
                    try (Connection connection = open(properties, true, report)) {
                        verifySchema(connection, false);
                        State state = readState(connection);
                        summarize(state, report);
                        connection.rollback();
                        report.put("readOnlyRolledBack", true);
                        report.put("status", "INSPECTED");
                    }
                } else {
                    apply(properties, body, report);
                }
            }
            exit = 0;
        } catch (Exception error) {
            boolean mutation = Boolean.TRUE.equals(report.get("mutationsAttempted"));
            boolean commit = Boolean.TRUE.equals(report.get("commitAttempted"));
            boolean acknowledged = Boolean.TRUE.equals(report.get("commitAcknowledged"));
            report.put("status", acknowledged ? "COMMITTED_VERIFICATION_FAILED" : commit ? "COMMIT_OUTCOME_UNKNOWN"
                    : mutation ? (Boolean.TRUE.equals(report.get("rollbackConfirmed")) ? "ROLLED_BACK" : "MUTATION_OUTCOME_UNKNOWN")
                    : "STOPPED_BEFORE_MUTATION");
            report.put("reason", error instanceof Rejected ? error.getMessage() : "OPERATION_OR_VERIFICATION_FAILED");
            if (error instanceof SQLException sql && sql.getSQLState() != null
                    && sql.getSQLState().matches("[0-9A-Z]{5}")) report.put("sqlState", sql.getSQLState());
            report.put("nextAction", mutation ? "INSPECT_BEFORE_ANY_RETRY" : "REVIEW_INPUT_NO_MUTATION_ATTEMPTED");
        }
        report.put("checkedAt", Instant.now().toString());
        System.out.println(JSON.writeValueAsString(report));
        System.exit(exit);
    }

    private static String verifiedBody(Path root) throws Exception {
        require(Files.isRegularFile(root.resolve(FILE)), "SQL_FILE_REQUIRED");
        require(Files.isRegularFile(root.resolve("database/place_registration/SQL_MANIFEST.sha256")), "MANIFEST_REQUIRED");
        Path file = root.resolve(FILE).toRealPath();
        Path manifest = root.resolve("database/place_registration/SQL_MANIFEST.sha256").toRealPath();
        require(file.startsWith(root) && manifest.startsWith(root), "FILE_TARGET_REJECTED");
        byte[] bytes = Files.readAllBytes(file);
        require(HASH.equals(sha256(bytes)), "SQL_HASH_MISMATCH");
        List<String> entries = Files.readAllLines(manifest, StandardCharsets.UTF_8).stream()
                .map(String::trim).filter(line -> !line.isEmpty() && !line.startsWith("#")).toList();
        require(entries.equals(List.of(HASH + "  " + FILE)), "MANIFEST_MISMATCH");
        String sql = new String(bytes, StandardCharsets.UTF_8);
        int begin = sql.indexOf("\nBEGIN;\n");
        require(begin >= 0 && sql.endsWith("COMMIT;\n"), "TRANSACTION_ENVELOPE_REJECTED");
        // Hash-pinned file only. JDBC owns the transaction; never split DO blocks on semicolons.
        return sql.substring(begin + "\nBEGIN;\n".length(), sql.length() - "COMMIT;\n".length());
    }

    private static Properties connectionProperties() throws Exception {
        require("svc.sel3.cloudtype.app".equals(System.getenv("DB_HOST"))
                && "31579".equals(System.getenv("DB_PORT")) && "forest_agent".equals(System.getenv("DB_NAME")), "TARGET_REJECTED");
        String ssl = System.getenv("DB_SSL_MODE");
        require(ssl != null && Set.of("require", "verify-ca", "verify-full", "disable").contains(ssl), "SSL_MODE_REQUIRED");
        Properties properties = new Properties();
        for (String key : List.of("DB_USERNAME", "DB_PASSWORD"))
            require(System.getenv(key) != null && !System.getenv(key).isBlank(), "CREDENTIALS_REQUIRED");
        properties.setProperty("user", System.getenv("DB_USERNAME"));
        properties.setProperty("password", System.getenv("DB_PASSWORD"));
        properties.setProperty("sslmode", ssl);
        properties.setProperty("connectTimeout", "5");
        properties.setProperty("socketTimeout", "40");
        String certificate = System.getenv("DB_SSL_ROOT_CERT");
        if (certificate != null && !certificate.isBlank()) properties.setProperty("sslrootcert", certificate);
        return properties;
    }

    private static Connection open(Properties properties, boolean readOnly, Map<String, Object> report) throws Exception {
        report.put("connectionAttempted", true);
        Connection connection = DriverManager.getConnection("jdbc:postgresql://svc.sel3.cloudtype.app:31579/forest_agent", properties);
        try {
            connection.setReadOnly(readOnly);
            connection.setAutoCommit(false);
            try (var statement = connection.createStatement()) {
                statement.setQueryTimeout(10);
                try (var result = statement.executeQuery("""
                        SELECT current_database(), current_setting('server_encoding'), current_setting('TimeZone'),
                          COALESCE((SELECT ssl FROM pg_stat_ssl WHERE pid=pg_backend_pid()),false)
                        """)) {
                    require(result.next() && "forest_agent".equals(result.getString(1))
                            && "UTF8".equals(result.getString(2)) && "Asia/Seoul".equals(result.getString(3)), "DATABASE_IDENTITY_REJECTED");
                    require("disable".equals(properties.getProperty("sslmode")) || result.getBoolean(4), "TLS_REQUIRED");
                    report.put("ssl", result.getBoolean(4));
                }
            }
            return connection;
        } catch (Exception error) {
            connection.close();
            throw error;
        }
    }

    private static void verifySchema(Connection connection, boolean apply) throws Exception {
        try (var statement = connection.createStatement()) {
            statement.setQueryTimeout(10);
            try (var result = statement.executeQuery("""
                    SELECT c.relkind='r' AND c.relpersistence='p' AND NOT c.relrowsecurity AND NOT c.relforcerowsecurity,
                      NOT EXISTS (SELECT 1 FROM pg_trigger WHERE tgrelid=c.oid AND NOT tgisinternal),
                      NOT EXISTS (SELECT 1 FROM pg_rewrite WHERE ev_class=c.oid),
                      has_table_privilege(current_user,c.oid,'SELECT'), has_table_privilege(current_user,c.oid,'INSERT')
                    FROM pg_class c WHERE c.oid=to_regclass('public.forests')
                    """)) {
                require(result.next() && result.getBoolean(1) && result.getBoolean(2) && result.getBoolean(3)
                        && result.getBoolean(4) && (!apply || result.getBoolean(5)), "FORESTS_SCHEMA_OR_PRIVILEGE_REJECTED");
            }
            Map<String, String> types = new LinkedHashMap<>();
            Set<String> required = new java.util.HashSet<>();
            try (var result = statement.executeQuery("""
                    SELECT a.attname,t.typname,a.attnotnull,a.attidentity,pg_get_expr(d.adbin,d.adrelid)
                    FROM pg_attribute a JOIN pg_type t ON t.oid=a.atttypid
                    LEFT JOIN pg_attrdef d ON d.adrelid=a.attrelid AND d.adnum=a.attnum
                    WHERE a.attrelid=to_regclass('public.forests') AND a.attnum>0 AND NOT a.attisdropped
                    """)) {
                while (result.next()) {
                    String name = result.getString(1);
                    types.put(name, result.getString(2));
                    if (result.getBoolean(3)) required.add(name);
                    if ("id".equals(name)) require("d".equals(result.getString(4)), "IDENTITY_DEFAULT_REJECTED");
                    if ("created_at".equals(name)) require("now()".equals(result.getString(5)), "CREATED_AT_DEFAULT_REJECTED");
                }
            }
            require(COLUMN_TYPES.equals(types) && REQUIRED_COLUMNS.equals(required), "FORESTS_COLUMNS_REJECTED");
            if (apply) try (var result = statement.executeQuery("""
                    SELECT has_sequence_privilege(current_user,pg_get_serial_sequence('public.forests','id'),'USAGE')
                    """)) {
                require(result.next() && result.getBoolean(1), "IDENTITY_PRIVILEGE_REJECTED");
            }
        }
    }

    private record State(long realCount, long sampleCount, Map<Long, String> preserved, List<JsonNode> candidates,
                         boolean baselineMatches) {}

    private static State readState(Connection connection) throws Exception {
        try (var statement = connection.createStatement()) {
            statement.setQueryTimeout(10);
            long realCount;
            long sampleCount;
            boolean baseline;
            try (var result = statement.executeQuery("""
                    SELECT count(*) FILTER(WHERE NOT is_sample), count(*) FILTER(WHERE is_sample),
                      EXISTS(SELECT 1 FROM public.forests WHERE id=1 AND name='광교산 산림욕장' AND NOT is_sample
                        AND latitude=37.3014583000::double precision AND longitude=127.0236043000::double precision)
                      AND EXISTS(SELECT 1 FROM public.forests WHERE id=2 AND name='노적봉공원' AND NOT is_sample
                        AND latitude=37.3203400252::double precision AND longitude=126.8524196293::double precision)
                      AND EXISTS(SELECT 1 FROM public.forests WHERE id=900001 AND is_sample)
                    FROM public.forests
                    """)) {
                require(result.next(), "STATE_READ_FAILED");
                realCount = result.getLong(1);
                sampleCount = result.getLong(2);
                baseline = result.getBoolean(3);
            }
            Map<Long, String> preserved = new LinkedHashMap<>();
            List<JsonNode> candidates = new ArrayList<>();
            try (var query = connection.prepareStatement("""
                    SELECT id,to_jsonb(f)::text FROM public.forests f
                    WHERE id IN(1,2,900001) OR (NOT is_sample AND
                      (name ILIKE '%칠보%' OR source_url=? OR
                        (latitude=37.260598::double precision AND longitude=126.932081::double precision)))
                    ORDER BY id LIMIT 12
                    """)) {
                query.setQueryTimeout(10);
                query.setString(1, SOURCE);
                try (var result = query.executeQuery()) {
                    int count = 0;
                    while (result.next()) {
                        require(++count <= 11, "INSPECTION_SCOPE_EXCEEDED");
                        long id = result.getLong(1);
                        String row = result.getString(2);
                        if (PRESERVED_IDS.contains(id)) preserved.put(id, row);
                        JsonNode node = JSON.readTree(row);
                        if (!node.path("is_sample").asBoolean() && (node.path("name").asText().contains("칠보")
                                || SOURCE.equals(node.path("source_url").asText())
                                || (node.path("latitude").asDouble() == 37.260598 && node.path("longitude").asDouble() == 126.932081)))
                            candidates.add(node);
                    }
                }
            }
            return new State(realCount, sampleCount, preserved, candidates, baseline);
        }
    }

    private static boolean ready(State state) {
        return state.realCount == 2 && state.sampleCount == 1 && state.baselineMatches
                && state.preserved.keySet().equals(PRESERVED_IDS) && state.candidates.isEmpty();
    }

    private static void summarize(State state, Map<String, Object> report) throws Exception {
        report.put("realPlaces", state.realCount);
        report.put("samplePlaces", state.sampleCount);
        report.put("chilboCandidates", state.candidates.size());
        report.put("readyForInsert", ready(state));
        report.put("preservedRowsSha256", sha256(JSON.writeValueAsBytes(state.preserved)));
    }

    private static long verifyAfter(State before, State after) throws Exception {
        require(after.realCount == 3 && after.sampleCount == before.sampleCount && after.baselineMatches
                && after.preserved.equals(before.preserved) && after.candidates.size() == 1, "AFTER_STATE_REJECTED");
        JsonNode row = after.candidates.getFirst();
        long id = row.path("id").asLong();
        require(id > 0 && !PRESERVED_IDS.contains(id) && "칠보산".equals(row.path("name").asText())
                && row.path("latitude").asDouble() == 37.260598 && row.path("longitude").asDouble() == 126.932081
                && row.has("address") && row.get("address").isNull()
                && row.has("operating_info") && row.get("operating_info").isNull()
                && row.has("source_updated_at") && row.get("source_updated_at").isNull()
                && SOURCE.equals(row.path("source_url").asText()) && !row.path("is_sample").asBoolean()
                && row.hasNonNull("created_at"), "CHILBO_ROW_REJECTED");
        return id;
    }

    private static void apply(Properties properties, String body, Map<String, Object> report) throws Exception {
        State before;
        long inserted;
        try (Connection connection = open(properties, false, report)) {
            try {
                verifySchema(connection, true);
                try (var lock = connection.createStatement()) {
                    lock.setQueryTimeout(10);
                    lock.execute("SET LOCAL lock_timeout='5s'");
                    lock.execute("LOCK TABLE public.forests IN SHARE ROW EXCLUSIVE MODE");
                }
                before = readState(connection);
                require(ready(before), "BASELINE_NOT_READY_INSPECT_ONLY");
                report.put("beforePreservedRowsSha256", sha256(JSON.writeValueAsBytes(before.preserved)));
                report.put("mutationsAttempted", true);
                try (var statement = connection.createStatement()) {
                    statement.setQueryTimeout(35);
                    boolean result = statement.execute(body);
                    while (result || statement.getUpdateCount() != -1) {
                        if (result) statement.getResultSet().close();
                        result = statement.getMoreResults();
                    }
                }
                inserted = verifyAfter(before, readState(connection));
                report.put("commitAttempted", true);
                connection.commit();
                report.put("commitAcknowledged", true);
            } catch (Exception error) {
                if (!Boolean.TRUE.equals(report.get("commitAttempted"))) {
                    report.put("rollbackAttempted", true);
                    try { connection.rollback(); report.put("rollbackConfirmed", true); }
                    catch (SQLException ignored) { report.put("rollbackConfirmed", false); }
                }
                throw error;
            }
        }
        try (Connection connection = open(properties, true, report)) {
            verifySchema(connection, false);
            State after = readState(connection);
            require(inserted == verifyAfter(before, after), "NEW_CONNECTION_ID_MISMATCH");
            connection.rollback();
            report.put("freshConnectionVerified", true);
            report.put("newForestId", Long.toString(inserted));
            report.put("realPlaces", after.realCount);
            report.put("samplePlaces", after.sampleCount);
            report.put("preservedRowsUnchanged", true);
            report.put("status", "APPLIED_AND_VERIFIED");
        }
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static void require(boolean condition, String code) throws Rejected {
        if (!condition) throw new Rejected(code);
    }

    private static final class Rejected extends Exception {
        private Rejected(String code) { super(code); }
    }
}
