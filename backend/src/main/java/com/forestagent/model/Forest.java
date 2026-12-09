package com.forestagent.model;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "forests")
public class Forest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "name", nullable = false, columnDefinition = "text")
    private String name;

    @Column(name = "address", nullable = true, columnDefinition = "text")
    private String address;

    @Column(name = "latitude", nullable = false)
    private Double latitude;

    @Column(name = "longitude", nullable = false)
    private Double longitude;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "operating_info", nullable = true, columnDefinition = "jsonb")
    private JsonNode operatingInfo;

    @Column(name = "source_url", nullable = false, columnDefinition = "text")
    private String sourceUrl;

    @Column(name = "source_updated_at", nullable = true)
    private Instant sourceUpdatedAt;

    @Column(name = "is_sample", nullable = false)
    private Boolean isSample;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Forest() {
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public JsonNode getOperatingInfo() {
        return operatingInfo;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public Instant getSourceUpdatedAt() {
        return sourceUpdatedAt;
    }

    public Boolean getIsSample() {
        return isSample;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

}
