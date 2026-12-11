package com.forestagent.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.forestagent.config.PlanMonitoringConfig;
import com.forestagent.dto.MonitoringPreflightDto;
import com.forestagent.repository.MonitoringTargetQuery;
import com.forestagent.service.*;
import java.sql.*;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/** Local explicit read-only diagnostic. Does not create a Spring context or start a server. */
public final class MonitoringPreflight {
    public static void main(String[] args) throws Exception {
        var mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("mutationsAttempted", false); report.put("externalCallsAttempted", false);
        report.put("stage", "VALIDATING_REQUEST");
        int exit = 0;
        try {
            int limit = args.length == 0 ? MonitoringTargetService.DEFAULT_LIMIT : Integer.parseInt(args[0]);
            if (args.length != 0 && args.length != 1 && args.length != 3) throw new IllegalArgumentException("Invalid diagnostic arguments");
            var cursor = args.length == 3 ? new MonitoringPreflightDto.Cursor(OffsetDateTime.parse(args[1]).toInstant(), args[2]) : null;
            MonitoringTargetService.validate(limit, cursor);
            new PlanMonitoringConfig(new StandardEnvironment());
            if (!"svc.sel3.cloudtype.app".equals(System.getenv("DB_HOST")) || !"31579".equals(System.getenv("DB_PORT"))
                    || !"forest_agent".equals(System.getenv("DB_NAME"))) throw new IllegalArgumentException("Dedicated target required");
            String ssl = Objects.requireNonNullElse(System.getenv("DB_SSL_MODE"), "require");
            if (!Set.of("require", "verify-ca", "verify-full", "disable").contains(ssl)) throw new IllegalArgumentException("Explicit SSL policy required");
            Properties config = new Properties();
            config.setProperty("user", Objects.requireNonNull(System.getenv("DB_USERNAME")));
            config.setProperty("password", Objects.requireNonNull(System.getenv("DB_PASSWORD")));
            config.setProperty("sslmode", ssl); config.setProperty("connectTimeout", "5"); config.setProperty("socketTimeout", "5");
            String cert = System.getenv("DB_SSL_ROOT_CERT");
            if (cert != null && !cert.isBlank()) config.setProperty("sslrootcert", cert);
            report.put("stage", "CONNECTING");
            try (var connection = DriverManager.getConnection("jdbc:postgresql://svc.sel3.cloudtype.app:31579/forest_agent", config)) {
                report.put("stage", "READING");
                connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
                connection.setReadOnly(true); connection.setAutoCommit(false);
                var jdbc = new JdbcTemplate(new SingleConnectionDataSource(connection, true)); jdbc.setQueryTimeout(5);
                report.put("database", jdbc.queryForObject("SELECT current_database()", String.class));
                report.put("readOnly", jdbc.queryForObject("SELECT current_setting('transaction_read_only')", String.class));
                var service = new MonitoringTargetService(new MonitoringTargetQuery(jdbc));
                report.put("result", new MonitoringCoordinator(service).prepare(limit, cursor));
                report.put("transactionIsolation", "REPEATABLE_READ");
                connection.rollback();
                report.put("status", "INSPECTED_READ_ONLY");
                report.put("stage", "COMPLETE");
            }
        } catch (Exception error) {
            exit = 1; report.put("status", "STOPPED");
            report.put("errorClass", error.getClass().getSimpleName());
            if (error instanceof SQLException sql) report.put("sqlState", Objects.toString(sql.getSQLState(), "UNKNOWN"));
            // Never emit raw exception messages, connection strings, environment values, or stack traces.
        }
        mapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        System.out.println(mapper.writeValueAsString(report));
        if (exit != 0) System.exit(exit);
    }
}
