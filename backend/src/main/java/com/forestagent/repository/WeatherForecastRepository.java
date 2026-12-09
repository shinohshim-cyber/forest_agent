package com.forestagent.repository;

import com.forestagent.model.WeatherForecast;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WeatherForecastRepository extends JpaRepository<WeatherForecast, Long> {
    List<WeatherForecast> findByForestIdAndIsSampleAndValidAtGreaterThanEqualAndValidAtLessThanOrderByIssuedAtDescValidAtAsc(
            Long forestId, boolean isSample, Instant from, Instant to);
}
