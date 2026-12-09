package com.forestagent.model;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "phytoncide_models")
public class PhytoncideModel {
    @Id
    @Column(name = "model_version", nullable = false, columnDefinition = "text")
    private String modelVersion;

    @Column(name = "source_url", nullable = false, columnDefinition = "text")
    private String sourceUrl;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "configuration", nullable = false, columnDefinition = "jsonb")
    private JsonNode configuration;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "text")
    private ModelStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PhytoncideModel() {
    }

    public String getModelVersion() {
        return modelVersion;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public JsonNode getConfiguration() {
        return configuration;
    }

    public ModelStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

}
