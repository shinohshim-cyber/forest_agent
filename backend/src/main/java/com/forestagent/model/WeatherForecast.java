package com.forestagent.model;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "weather_forecasts")
public class WeatherForecast {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "forest_id", nullable = false)
    private Forest forest;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "valid_at", nullable = false)
    private Instant validAt;

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;

    @Column(name = "temperature_c", nullable = true, precision = 6, scale = 2)
    private BigDecimal temperatureC;

    @Column(name = "humidity_pct", nullable = true, precision = 5, scale = 2)
    private BigDecimal humidityPct;

    @Column(name = "wind_mps", nullable = true, precision = 7, scale = 2)
    private BigDecimal windMps;

    @Column(name = "rain_mm", nullable = true, precision = 8, scale = 2)
    private BigDecimal rainMm;

    @Column(name = "rain_probability_pct", nullable = true, precision = 5, scale = 2)
    private BigDecimal rainProbabilityPct;

    @Column(name = "source", nullable = false, columnDefinition = "text")
    private String source;

    @Column(name = "location_code", nullable = false, columnDefinition = "text")
    private String locationCode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_data", nullable = true, columnDefinition = "jsonb")
    private JsonNode rawData;

    @Column(name = "is_sample", nullable = false)
    private Boolean isSample;

    protected WeatherForecast() {
    }

    public Long getId() {
        return id;
    }

    public Forest getForest() {
        return forest;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public Instant getValidAt() {
        return validAt;
    }

    public Instant getFetchedAt() {
        return fetchedAt;
    }

    public BigDecimal getTemperatureC() {
        return temperatureC;
    }

    public BigDecimal getHumidityPct() {
        return humidityPct;
    }

    public BigDecimal getWindMps() {
        return windMps;
    }

    public BigDecimal getRainMm() {
        return rainMm;
    }

    public BigDecimal getRainProbabilityPct() {
        return rainProbabilityPct;
    }

    public String getSource() {
        return source;
    }

    public String getLocationCode() {
        return locationCode;
    }

    public JsonNode getRawData() {
        return rawData;
    }

    public Boolean getIsSample() {
        return isSample;
    }

    public WeatherForecast(Forest forest, Instant issuedAt, Instant validAt, Instant fetchedAt, BigDecimal temperatureC, BigDecimal humidityPct, BigDecimal windMps, BigDecimal rainMm, BigDecimal rainProbabilityPct, String source, String locationCode, JsonNode rawData, Boolean isSample) {
        this.forest = forest;
        this.issuedAt = issuedAt;
        this.validAt = validAt;
        this.fetchedAt = fetchedAt;
        this.temperatureC = temperatureC;
        this.humidityPct = humidityPct;
        this.windMps = windMps;
        this.rainMm = rainMm;
        this.rainProbabilityPct = rainProbabilityPct;
        this.source = source;
        this.locationCode = locationCode;
        this.rawData = rawData;
        this.isSample = isSample;
    }
}
