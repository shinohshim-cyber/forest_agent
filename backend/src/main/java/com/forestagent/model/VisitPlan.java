package com.forestagent.model;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "visit_plans")
public class VisitPlan {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "forest_id", nullable = false)
    private Forest forest;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "session_id", nullable = true)
    private ChatSession session;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "text")
    private PlanStatus status;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "preferences", nullable = false, columnDefinition = "jsonb")
    private JsonNode preferences;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "visit_score_id", nullable = true)
    private VisitScore visitScore;

    @Column(name = "last_evaluated_at", nullable = true)
    private Instant lastEvaluatedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected VisitPlan() {
    }

    public static VisitPlan create(Forest forest, ChatSession session, Instant startAt, Instant endAt, JsonNode preferences) {
        VisitPlan plan = new VisitPlan();
        plan.forest = forest;
        plan.session = session;
        plan.startAt = startAt;
        plan.endAt = endAt;
        plan.preferences = preferences.deepCopy();
        plan.status = PlanStatus.SCHEDULED;
        plan.createdAt = Instant.now();
        plan.updatedAt = plan.createdAt;
        return plan;
    }

    public void revise(Forest forest, Instant startAt, Instant endAt, JsonNode preferences) {
        this.forest = forest;
        this.startAt = startAt;
        this.endAt = endAt;
        this.preferences = preferences.deepCopy();
        this.visitScore = null;
        this.lastEvaluatedAt = null;
        this.updatedAt = Instant.now();
    }

    public void cancel() {
        status = PlanStatus.CANCELLED;
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Forest getForest() {
        return forest;
    }

    public ChatSession getSession() {
        return session;
    }

    public Instant getStartAt() {
        return startAt;
    }

    public Instant getEndAt() {
        return endAt;
    }

    public PlanStatus getStatus() {
        return status;
    }

    public Long getVersion() {
        return version;
    }

    public JsonNode getPreferences() {
        return preferences;
    }

    public VisitScore getVisitScore() {
        return visitScore;
    }

    public Instant getLastEvaluatedAt() {
        return lastEvaluatedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

}
