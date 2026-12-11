package com.forestagent.model;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "plan_recommendations")
public class PlanRecommendation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private VisitPlan plan;

    @Column(name = "base_plan_version", nullable = false)
    private Long basePlanVersion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "forest_id", nullable = false)
    private Forest forest;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "old_score_id", nullable = true)
    private VisitScore oldScore;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "new_score_id", nullable = true)
    private VisitScore newScore;

    @Column(name = "environment_version", nullable = false, columnDefinition = "text")
    private String environmentVersion;

    @Column(name = "reason", nullable = false, columnDefinition = "text")
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "text")
    private ProposalStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "decided_at", nullable = true)
    private Instant decidedAt;

    protected PlanRecommendation() {
    }

    public void reject() { status = ProposalStatus.REJECTED; decidedAt = Instant.now(); }
    public void approve() { status = ProposalStatus.APPROVED; decidedAt = Instant.now(); }

    public Long getId() {
        return id;
    }

    public VisitPlan getPlan() {
        return plan;
    }

    public Long getBasePlanVersion() {
        return basePlanVersion;
    }

    public Forest getForest() {
        return forest;
    }

    public Instant getStartAt() {
        return startAt;
    }

    public Instant getEndAt() {
        return endAt;
    }

    public VisitScore getOldScore() {
        return oldScore;
    }

    public VisitScore getNewScore() {
        return newScore;
    }

    public String getEnvironmentVersion() {
        return environmentVersion;
    }

    public String getReason() {
        return reason;
    }

    public ProposalStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

}
