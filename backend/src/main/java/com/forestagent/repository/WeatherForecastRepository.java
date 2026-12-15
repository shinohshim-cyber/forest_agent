package com.forestagent.repository;

import com.forestagent.model.WeatherForecast;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WeatherForecastRepository extends JpaRepository<WeatherForecast, Long> {
    @org.springframework.data.jpa.repository.Query("select max(w.issuedAt) from WeatherForecast w where w.forest.id = :id and w.isSample = :sample and (:sample = true or (w.source = 'KMA_VILAGE_FCST' and w.locationCode = :grid))")
    Instant latestSavedIssue(Long id, boolean sample, String grid);

    @org.springframework.data.jpa.repository.Query("select min(w.validAt), max(w.validAt), max(w.fetchedAt) from WeatherForecast w where w.forest.id = :id and w.isSample = :sample and w.issuedAt = :issued and (:sample = true or (w.source = 'KMA_VILAGE_FCST' and w.locationCode = :grid))")
    List<Object[]> savedRange(Long id, boolean sample, String grid, Instant issued);

    @org.springframework.data.jpa.repository.Query("select w from WeatherForecast w where w.forest.id = :id and w.isSample = :sample and w.issuedAt = :issued and w.validAt >= :from and w.validAt < :to and (:sample = true or (w.source = 'KMA_VILAGE_FCST' and w.locationCode = :grid)) order by w.validAt, w.id")
    List<WeatherForecast> savedSlots(Long id, boolean sample, String grid, Instant issued,
            Instant from, Instant to, org.springframework.data.domain.Pageable limit);

    List<WeatherForecast> findByForestIdAndIsSampleAndValidAtGreaterThanEqualAndValidAtLessThanOrderByIssuedAtDescValidAtAsc(
            Long forestId, boolean isSample, Instant from, Instant to);
}
