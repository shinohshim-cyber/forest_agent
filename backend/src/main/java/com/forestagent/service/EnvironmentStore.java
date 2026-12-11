package com.forestagent.service;

import com.forestagent.client.AirQualityClient;
import com.forestagent.client.WeatherClient;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("db")
public class EnvironmentStore {
    private final JdbcTemplate jdbc;

    public EnvironmentStore(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(timeout = 5)
    public void weather(Long forestId, List<WeatherClient.Slot> slots, Instant fetchedAt) {
        jdbc.queryForObject("SELECT id FROM forests WHERE id=? AND is_sample=false FOR UPDATE", Long.class, forestId);
        List<Object[]> parameters = slots.stream().map(slot -> new Object[] {
                forestId, slot.issuedAt().atOffset(ZoneOffset.UTC), slot.validAt().atOffset(ZoneOffset.UTC),
                fetchedAt.atOffset(ZoneOffset.UTC), slot.temperature(), slot.humidity(), slot.wind(),
                slot.rain(), slot.probability(), WeatherClient.SOURCE, slot.locationCode(), slot.evidence().toString()
        }).toList();
        jdbc.batchUpdate("""
                INSERT INTO weather_forecasts
                (forest_id, issued_at, valid_at, fetched_at, temperature_c, humidity_pct, wind_mps,
                 rain_mm, rain_probability_pct, source, location_code, raw_data, is_sample)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), false)
                ON CONFLICT (forest_id, source, issued_at, valid_at, is_sample) DO NOTHING
                """, parameters);
    }

    @Transactional(timeout = 5)
    public void air(Long forestId, AirQualityClient.Observation value, Instant fetchedAt) {
        jdbc.queryForObject("SELECT id FROM forests WHERE id=? AND is_sample=false FOR UPDATE", Long.class, forestId);
        jdbc.update("""
                INSERT INTO air_quality
                (forest_id, station_name, observed_at, fetched_at, pm10, pm25, source, is_sample)
                VALUES (?, ?, ?, ?, ?, ?, ?, false)
                ON CONFLICT (forest_id, station_name, observed_at, source, is_sample) DO NOTHING
                """, forestId, value.stationName(), value.observedAt().atOffset(ZoneOffset.UTC),
                fetchedAt.atOffset(ZoneOffset.UTC), value.pm10(), value.pm25(), AirQualityClient.SOURCE);
    }
}
