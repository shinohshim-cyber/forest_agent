package com.forestagent.model;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "phytoncide_indices")
public class PhytoncideIndex {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "forest_id", nullable = false)
    private Forest forest;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "weather_id", nullable = true)
    private WeatherForecast weather;

    @Column(name = "valid_at", nullable = false)
    private Instant validAt;

    @Column(name = "calculated_at", nullable = false)
    private Instant calculatedAt;

    @Column(name = "concentration_ng_sm3", nullable = true, precision = 14, scale = 6)
    private BigDecimal concentrationNgSm3;

    @Column(name = "species_version", nullable = true, columnDefinition = "text")
    private String speciesVersion;

    @Column(name = "score", nullable = true, precision = 5, scale = 2)
    private BigDecimal score;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "model_version", nullable = false)
    private PhytoncideModel model;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "text")
    private AnalysisStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "inputs", nullable = false, columnDefinition = "jsonb")
    private JsonNode inputs;

    @Column(name = "reason", nullable = true, columnDefinition = "text")
    private String reason;

    @Column(name = "is_sample", nullable = false)
    private Boolean isSample;

    protected PhytoncideIndex() {
    }

    public Long getId() {
        return id;
    }

    public Forest getForest() {
        return forest;
    }

    public WeatherForecast getWeather() {
        return weather;
    }

    public Instant getValidAt() {
        return validAt;
    }

    public Instant getCalculatedAt() {
        return calculatedAt;
    }

    public BigDecimal getConcentrationNgSm3() {
        return concentrationNgSm3;
    }

    public String getSpeciesVersion() {
        return speciesVersion;
    }

    public BigDecimal getScore() {
        return score;
    }

    public PhytoncideModel getModel() {
        return model;
    }

    public AnalysisStatus getStatus() {
        return status;
    }

    public JsonNode getInputs() {
        return inputs;
    }

    public String getReason() {
        return reason;
    }

    public Boolean getIsSample() {
        return isSample;
    }

}
