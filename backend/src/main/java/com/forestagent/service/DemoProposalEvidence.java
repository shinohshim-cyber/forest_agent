package com.forestagent.service;

import com.fasterxml.jackson.databind.*;
import com.forestagent.config.DemoReplanningConfig;
import com.forestagent.dto.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
@Profile("db")
public class DemoProposalEvidence {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    public DemoProposalEvidence(JdbcTemplate jdbc, ObjectMapper mapper) { this.jdbc = jdbc; this.mapper = mapper; }
    public JsonNode find(String id) {
        var rows = jdbc.queryForList("""
                SELECT plan_id,tool_summary::text AS summary FROM agent_execution_logs
                WHERE execution_type='REPLAN' AND status='SUCCESS' AND provider IS NULL AND model_name IS NULL
                AND tool_summary->>'proposalId'=?
                """, id);
        if (rows.isEmpty()) return null;
        if (rows.size() != 1) throw PlanPolicy.failure("PROPOSAL_EVIDENCE_CHANGED", "제안 근거가 일치하지 않습니다.");
        try {
            var data = mapper.readTree(rows.getFirst().get("summary").toString());
            if (!java.util.Objects.toString(rows.getFirst().get("plan_id"), "").equals(data.path("planId").asText()))
                throw PlanPolicy.failure("PROPOSAL_EVIDENCE_CHANGED", "제안 근거의 일정이 다릅니다.");
            return data;
        }
        catch (com.fasterxml.jackson.core.JsonProcessingException error) { throw PlanPolicy.failure("PROPOSAL_EVIDENCE_CHANGED", "제안 근거 형식이 올바르지 않습니다."); }
    }
    public boolean tagged(JsonNode data) {
        return data != null && data.path("isSample").isBoolean() && data.path("isSample").booleanValue()
                && DemoReplanningConfig.KIND.equals(data.path("evidenceKind").asText())
                && DemoReplanningConfig.POLICY.equals(data.path("proposalPolicyVersion").asText())
                && DemoReplanningConfig.SCENARIO.equals(data.path("scenarioId").asText());
    }
    public ProposalDto decorate(ProposalDto p) {
        var data = find(p.id());
        if (!tagged(data) || !p.isSample() || !p.planId().equals(data.path("planId").asText())
                || !p.basePlanVersion().equals(data.path("basePlanVersion").asText())
                || !p.environmentVersion().equals(data.path("environmentVersion").asText())) return p;
        return new ProposalDto(p.id(), p.planId(), p.basePlanVersion(), p.forestId(), p.startAt(), p.endAt(), p.oldScoreId(), p.newScoreId(),
                p.environmentVersion(), p.reason(), p.status(), p.createdAt(), p.expiresAt(), p.decidedAt(), true,
                DemoReplanningConfig.KIND, DemoReplanningConfig.SCENARIO, DemoReplanningConfig.POLICY);
    }
    public NotificationDto decorate(NotificationDto n) {
        var data = find(n.recommendationId());
        if (!tagged(data) || !n.isSample() || !n.planId().equals(data.path("planId").asText())) return n;
        return new NotificationDto(n.id(), n.recommendationId(), n.planId(), n.title(), n.message(), n.createdAt(), n.readAt(), true,
                DemoReplanningConfig.KIND, DemoReplanningConfig.SCENARIO, DemoReplanningConfig.POLICY);
    }
}
