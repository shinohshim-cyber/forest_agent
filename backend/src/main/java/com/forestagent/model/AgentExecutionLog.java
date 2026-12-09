package com.forestagent.model;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "agent_execution_logs")
public class AgentExecutionLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "request_id", nullable = false)
    private UUID requestId;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "session_id", nullable = true)
    private ChatSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "plan_id", nullable = true)
    private VisitPlan plan;

    @Enumerated(EnumType.STRING)
    @Column(name = "execution_type", nullable = false, columnDefinition = "text")
    private ExecutionType executionType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "text")
    private ExecutionStatus status;

    @Column(name = "provider", nullable = true, columnDefinition = "text")
    private String provider;

    @Column(name = "model_name", nullable = true, columnDefinition = "text")
    private String modelName;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at", nullable = true)
    private Instant finishedAt;

    @Column(name = "error_code", nullable = true, columnDefinition = "text")
    private String errorCode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "tool_summary", nullable = true, columnDefinition = "jsonb")
    private JsonNode toolSummary;

    protected AgentExecutionLog() {
    }

    public Long getId() {
        return id;
    }

    public UUID getRequestId() {
        return requestId;
    }

    public ChatSession getSession() {
        return session;
    }

    public VisitPlan getPlan() {
        return plan;
    }

    public ExecutionType getExecutionType() {
        return executionType;
    }

    public ExecutionStatus getStatus() {
        return status;
    }

    public String getProvider() {
        return provider;
    }

    public String getModelName() {
        return modelName;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public JsonNode getToolSummary() {
        return toolSummary;
    }

}
