package com.forestagent.model;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "visit_scores")
public class VisitScore {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "forest_id", nullable = false)
    private Forest forest;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "phytoncide_id", nullable = true)
    private PhytoncideIndex phytoncide;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "weather_id", nullable = true)
    private WeatherForecast weather;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "air_quality_id", nullable = true)
    private AirQuality airQuality;

    @Column(name = "valid_at", nullable = false)
    private Instant validAt;

    @Column(name = "calculated_at", nullable = false)
    private Instant calculatedAt;

    @Column(name = "score", nullable = true, precision = 5, scale = 2)
    private BigDecimal score;

    @Column(name = "model_version", nullable = false, columnDefinition = "text")
    private String modelVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "text")
    private VisitStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "inputs", nullable = false, columnDefinition = "jsonb")
    private JsonNode inputs;

    @Column(name = "reason", nullable = true, columnDefinition = "text")
    private String reason;

    @Column(name = "is_sample", nullable = false)
    private Boolean isSample;

    protected VisitScore() {
    }

    public Long getId() {
        return id;
    }

    public Forest getForest() {
        return forest;
    }

    public PhytoncideIndex getPhytoncide() {
        return phytoncide;
    }

    public WeatherForecast getWeather() {
        return weather;
    }

    public AirQuality getAirQuality() {
        return airQuality;
    }

    public Instant getValidAt() {
        return validAt;
    }

    public Instant getCalculatedAt() {
        return calculatedAt;
    }

    public BigDecimal getScore() {
        return score;
    }

    public String getModelVersion() {
        return modelVersion;
    }

    public VisitStatus getStatus() {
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
