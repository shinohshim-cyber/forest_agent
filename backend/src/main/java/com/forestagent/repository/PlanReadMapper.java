package com.forestagent.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.forestagent.dto.PlanDto;
import com.forestagent.service.ObservationTrialPolicy;
import java.sql.*;

/** Shared fixed SELECT shape; preferences are validated, never printed by a diagnostic. */
public final class PlanReadMapper {
    private PlanReadMapper() {}
    public static final String SELECT = """
            SELECT p.id::text,p.forest_id::text,f.name AS forest_name,p.session_id::text,p.start_at,p.end_at,
            p.status,p.version::text,p.preferences::text,p.visit_score_id::text,p.last_evaluated_at,p.created_at,p.updated_at,f.is_sample
            FROM visit_plans p JOIN forests f ON f.id=p.forest_id
            """;
    public static PlanDto read(ResultSet row, int index) throws SQLException {
        try {
            var prefs = new ObjectMapper().readTree(row.getString("preferences"));
            return new PlanDto(row.getString("id"), row.getString("forest_id"), row.getString("forest_name"), row.getString("session_id"),
                    row.getTimestamp("start_at").toInstant(), row.getTimestamp("end_at").toInstant(), row.getString("status"), row.getString("version"),
                    prefs, row.getString("visit_score_id"), row.getTimestamp("last_evaluated_at") == null ? null : row.getTimestamp("last_evaluated_at").toInstant(),
                    row.getTimestamp("created_at").toInstant(), row.getTimestamp("updated_at").toInstant(), row.getBoolean("is_sample"),
                    prefs.path("policyVersion").asText(null), "UNKNOWN");
        } catch (com.fasterxml.jackson.core.JsonProcessingException error) { throw ObservationTrialPolicy.invalid(); }
    }
}
