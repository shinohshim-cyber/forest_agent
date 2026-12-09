package com.forestagent.model;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "forest_species")
public class ForestSpecies {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "forest_id", nullable = false)
    private Forest forest;

    @Column(name = "species_name", nullable = false, columnDefinition = "text")
    private String speciesName;

    @Enumerated(EnumType.STRING)
    @Column(name = "forest_type", nullable = false, columnDefinition = "text")
    private ForestType forestType;

    @Column(name = "area_ratio", nullable = false, precision = 7, scale = 6)
    private BigDecimal areaRatio;

    @Column(name = "analysis_radius_m", nullable = true)
    private Integer analysisRadiusM;

    @Column(name = "source_url", nullable = false, columnDefinition = "text")
    private String sourceUrl;

    @Column(name = "dataset_version", nullable = false, columnDefinition = "text")
    private String datasetVersion;

    protected ForestSpecies() {
    }

    public Long getId() {
        return id;
    }

    public Forest getForest() {
        return forest;
    }

    public String getSpeciesName() {
        return speciesName;
    }

    public ForestType getForestType() {
        return forestType;
    }

    public BigDecimal getAreaRatio() {
        return areaRatio;
    }

    public Integer getAnalysisRadiusM() {
        return analysisRadiusM;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public String getDatasetVersion() {
        return datasetVersion;
    }

}
