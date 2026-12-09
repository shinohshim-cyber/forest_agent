package com.forestagent.config;

import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("db")
public class DedicatedDatabaseConfig {
    @Bean
    public DataSource dataSource(@Value("${DB_HOST}") String host, @Value("${DB_PORT}") String port,
            @Value("${DB_NAME}") String database, @Value("${DB_USERNAME}") String username,
            @Value("${DB_PASSWORD}") String password, @Value("${DB_SSL_MODE:require}") String sslMode,
            @Value("${DB_SSL_ROOT_CERT:}") String certificate) {
        if (!"svc.sel3.cloudtype.app".equals(host) || !"31579".equals(port) || !"forest_agent".equals(database)) {
            throw new IllegalArgumentException("Only the dedicated forest_agent database endpoint is allowed");
        }
        // Explicitly approved personal-demo exception; never fall back after TLS failure.
        if (!java.util.Set.of("require", "verify-ca", "verify-full", "disable").contains(sslMode)
                || username.isBlank() || password.isBlank()) {
            throw new IllegalArgumentException("Database credentials and approved SSL mode are required");
        }
        HikariDataSource source = new HikariDataSource();
        source.setJdbcUrl("jdbc:postgresql://svc.sel3.cloudtype.app:31579/forest_agent?sslmode=" + sslMode);
        source.setUsername(username);
        source.setPassword(password);
        source.addDataSourceProperty("connectTimeout", "5");
        source.addDataSourceProperty("socketTimeout", "5");
        source.addDataSourceProperty("currentSchema", "public");
        if (!certificate.isBlank()) source.addDataSourceProperty("sslrootcert", certificate);
        source.setConnectionTimeout(5000);
        source.setValidationTimeout(2000);
        source.setMaximumPoolSize(3);
        source.setMinimumIdle(0);
        return source;
    }
}
