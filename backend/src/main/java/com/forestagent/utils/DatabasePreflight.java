package com.forestagent.utils;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import java.util.Set;

public final class DatabasePreflight {
    private DatabasePreflight() {}

    public static void main(String[] args) {
        String host = System.getenv("DB_HOST");
        String port = System.getenv("DB_PORT");
        String name = System.getenv("DB_NAME");
        String mode = System.getenv("DB_SSL_MODE");
        String user = System.getenv("DB_USERNAME");
        String password = System.getenv("DB_PASSWORD");
        if (!"svc.sel3.cloudtype.app".equals(host) || !"31579".equals(port) || !"forest_agent".equals(name)
                || mode == null || !Set.of("require", "verify-ca", "verify-full", "disable").contains(mode)
                || user == null || user.isBlank() || password == null || password.isBlank()) {
            System.out.println("{\"status\":\"CONFIGURATION_REQUIRED\",\"mutationsExecuted\":false}");
            System.exit(2);
        }
        Properties properties = new Properties();
        properties.setProperty("user", user);
        properties.setProperty("password", password);
        properties.setProperty("sslmode", mode);
        properties.setProperty("connectTimeout", "5");
        properties.setProperty("socketTimeout", "5");
        String certificate = System.getenv("DB_SSL_ROOT_CERT");
        if (certificate != null && !certificate.isBlank()) properties.setProperty("sslrootcert", certificate);
        try (Connection connection = DriverManager.getConnection(
                "jdbc:postgresql://" + host + ":" + port + "/forest_agent", properties)) {
            if (!"forest_agent".equals(connection.getCatalog())) {
                throw new SQLException("Unexpected database", "3D000");
            }
            connection.setReadOnly(true);
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                statement.setQueryTimeout(5);
                try (var result = statement.executeQuery("""
                        SELECT json_build_object(
                          'status', 'CHECKED',
                          'serverVersion', current_setting('server_version'),
                          'database', current_database(),
                          'encoding', current_setting('server_encoding'),
                          'timezone', current_setting('TimeZone'),
                          'databaseOwner', (SELECT pg_get_userbyid(datdba) = current_user
                            FROM pg_database WHERE datname = current_database()),
                          'publicSchemaOwner', (SELECT pg_get_userbyid(nspowner) = current_user
                            OR (pg_get_userbyid(nspowner) = 'pg_database_owner' AND
                              (SELECT pg_get_userbyid(datdba) = current_user FROM pg_database
                                WHERE datname = current_database()))
                            FROM pg_namespace WHERE nspname = 'public'),
                          'tableNames', COALESCE((SELECT json_agg(c.relname ORDER BY c.relname)
                            FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
                            WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p')), '[]'::json),
                          'otherUserTableCount', (SELECT count(*)
                            FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
                            WHERE n.nspname NOT IN ('public', 'information_schema')
                              AND n.nspname NOT LIKE 'pg_%' AND c.relkind IN ('r', 'p')),
                          'canCreateDatabase', COALESCE((SELECT rolcreatedb OR rolsuper
                            FROM pg_roles WHERE rolname = current_user), false),
                          'privilegedRole', COALESCE((SELECT rolsuper OR rolcreatedb OR rolcreaterole
                            OR rolreplication OR rolbypassrls FROM pg_roles WHERE rolname = current_user), true),
                          'targetExists', EXISTS (SELECT 1 FROM pg_database WHERE datname = 'forest_agent'),
                          'appRoleExists', EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'forest_agent_app'),
                          'canCreateRole', COALESCE((SELECT rolsuper OR rolcreaterole
                            FROM pg_roles WHERE rolname = current_user), false),
                          'publicSchemaCreateForPublic', EXISTS (SELECT 1 FROM pg_namespace n,
                            LATERAL aclexplode(COALESCE(n.nspacl, acldefault('n', n.nspowner))) a
                            WHERE n.nspname='public' AND a.grantee=0 AND a.privilege_type='CREATE'),
                          'publicDatabaseConnect', EXISTS (SELECT 1 FROM pg_database d,
                            LATERAL aclexplode(COALESCE(d.datacl, acldefault('d', d.datdba))) a
                            WHERE d.datname=current_database() AND a.grantee=0 AND a.privilege_type='CONNECT'),
                          'ssl', COALESCE((SELECT ssl FROM pg_stat_ssl WHERE pid = pg_backend_pid()), false),
                          'mutationsExecuted', false
                        )::text
                        """)) {
                    if (result.next()) System.out.println(result.getString(1));
                }
            } finally {
                connection.rollback();
            }
        } catch (SQLException error) {
            String state = error.getSQLState();
            state = state != null && state.matches("[0-9A-Z]{5}") ? state : "UNKNOWN";
            String message = error.getMessage() == null ? "" : error.getMessage().toLowerCase(java.util.Locale.ROOT);
            String reason = message.contains("does not support ssl") ? "TLS_NOT_SUPPORTED"
                    : message.contains("password authentication failed") ? "AUTHENTICATION_FAILED"
                    : message.contains("no pg_hba.conf") ? "ACCESS_RULE_REJECTED"
                    : message.contains("certificate") ? "TLS_CERTIFICATE_ERROR"
                    : message.contains("does not exist") ? "TARGET_DATABASE_UNAVAILABLE"
                    : "CONNECTION_REJECTED";
            System.out.println("{\"status\":\"CONNECTION_FAILED\",\"sqlState\":\"" + state
                    + "\",\"reason\":\"" + reason + "\",\"mutationsExecuted\":false}");
            System.exit(2);
        }
    }
}
