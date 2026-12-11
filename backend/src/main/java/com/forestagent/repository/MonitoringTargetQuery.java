package com.forestagent.repository;

import com.forestagent.dto.*;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;

@Repository
@Profile("db")
public class MonitoringTargetQuery {
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate named;

    public MonitoringTargetQuery(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.named = new NamedParameterJdbcTemplate(jdbc);
    }
    public Instant selectionTime() {
        if (!"on".equals(jdbc.queryForObject("SELECT current_setting('transaction_read_only')", String.class)))
            throw new IllegalStateException("Monitoring preparation requires a read-only transaction");
        return jdbc.queryForObject("SELECT transaction_timestamp()", Timestamp.class).toInstant();
    }
    public Map<String, Long> counts(Instant at) {
        var row = jdbc.queryForMap("""
                SELECT count(*) AS total,
                count(*) FILTER (WHERE f.is_sample) AS sample,
                count(*) FILTER (WHERE NOT f.is_sample AND p.status<>'SCHEDULED') AS inactive_actual,
                count(*) FILTER (WHERE NOT f.is_sample AND p.status='SCHEDULED' AND p.start_at<=?) AS not_future_actual,
                count(*) FILTER (WHERE NOT f.is_sample AND p.status='SCHEDULED' AND p.start_at>?) AS eligible
                FROM visit_plans p JOIN forests f ON f.id=p.forest_id
                """, at.atOffset(java.time.ZoneOffset.UTC), at.atOffset(java.time.ZoneOffset.UTC));
        Map<String, Long> result = new LinkedHashMap<>();
        for (String key : List.of("total", "sample", "inactive_actual", "not_future_actual", "eligible"))
            result.put(key, ((Number) row.get(key)).longValue());
        return Map.copyOf(result);
    }
    public List<MonitoringTargetDto> select(Instant at, int limit, MonitoringPreflightDto.Cursor cursor) {
        return select(at, limit, cursor, null);
    }
    public List<MonitoringTargetDto> select(Instant at, int limit, MonitoringPreflightDto.Cursor cursor, Set<Long> approvedIds) {
        Instant afterTime = cursor == null ? at : cursor.startAt();
        long afterId = cursor == null ? 0 : Long.parseLong(cursor.id());
        var params = new MapSqlParameterSource().addValue("at", at.atOffset(java.time.ZoneOffset.UTC))
                .addValue("afterTime", afterTime.atOffset(java.time.ZoneOffset.UTC)).addValue("afterId", afterId)
                .addValue("maxRows", limit + 1);
        String restriction = "";
        if (approvedIds != null) {
            if (approvedIds.isEmpty()) return List.of();
            params.addValue("approvedIds", approvedIds); restriction = " AND p.id IN (:approvedIds) ";
        }
        return named.query("""
                SELECT p.id,p.forest_id,p.version,p.start_at,p.end_at
                FROM visit_plans p JOIN forests f ON f.id=p.forest_id
                WHERE NOT f.is_sample AND p.status='SCHEDULED' AND p.start_at>:at
                AND (p.start_at>:afterTime OR (p.start_at=:afterTime AND p.id>:afterId))
                """ + restriction + " ORDER BY p.start_at,p.id LIMIT :maxRows", params, (rs, index) -> new MonitoringTargetDto(rs.getString("id"), rs.getString("forest_id"), rs.getString("version"),
                        rs.getTimestamp("start_at").toInstant(), rs.getTimestamp("end_at").toInstant()));
    }
}
