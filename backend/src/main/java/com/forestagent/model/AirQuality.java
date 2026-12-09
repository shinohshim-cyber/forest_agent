package com.forestagent.model;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "air_quality")
public class AirQuality {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "forest_id", nullable = false)
    private Forest forest;

    @Column(name = "station_name", nullable = false, columnDefinition = "text")
    private String stationName;

    @Column(name = "observed_at", nullable = false)
    private Instant observedAt;

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;

    @Column(name = "pm10", nullable = true, precision = 8, scale = 2)
    private BigDecimal pm10;

    @Column(name = "pm25", nullable = true, precision = 8, scale = 2)
    private BigDecimal pm25;

    @Column(name = "source", nullable = false, columnDefinition = "text")
    private String source;

    @Column(name = "is_sample", nullable = false)
    private Boolean isSample;

    protected AirQuality() {
    }

    public Long getId() {
        return id;
    }

    public Forest getForest() {
        return forest;
    }

    public String getStationName() {
        return stationName;
    }

    public Instant getObservedAt() {
        return observedAt;
    }

    public Instant getFetchedAt() {
        return fetchedAt;
    }

    public BigDecimal getPm10() {
        return pm10;
    }

    public BigDecimal getPm25() {
        return pm25;
    }

    public String getSource() {
        return source;
    }

    public Boolean getIsSample() {
        return isSample;
    }

    public AirQuality(Forest forest, String stationName, Instant observedAt, Instant fetchedAt, BigDecimal pm10, BigDecimal pm25, String source, Boolean isSample) {
        this.forest = forest;
        this.stationName = stationName;
        this.observedAt = observedAt;
        this.fetchedAt = fetchedAt;
        this.pm10 = pm10;
        this.pm25 = pm25;
        this.source = source;
        this.isSample = isSample;
    }
}
