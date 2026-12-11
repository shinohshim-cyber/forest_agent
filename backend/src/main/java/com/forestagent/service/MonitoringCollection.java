package com.forestagent.service;

import com.forestagent.client.AirQualityClient;
import com.forestagent.client.WeatherClient;
import java.time.Instant;
import java.util.*;
import java.util.function.Supplier;

/** Owned by one serialized cycle; never a singleton cache and never caches failed operations. */
public final class MonitoringCollection {
    public record WeatherKey(long forestId, String mappingVersion, int nx, int ny, Instant issuedAt) {}
    public record AirKey(long forestId, String mappingVersion, String station) {}
    private final Map<WeatherKey, List<WeatherClient.Slot>> weather = new HashMap<>();
    private final Map<AirKey, Optional<AirQualityClient.Observation>> air = new HashMap<>();
    private final int maxEntries;
    public MonitoringCollection(int maxEntries) {
        if (maxEntries < 1 || maxEntries > 200) throw new IllegalArgumentException("Invalid cycle cache bound");
        this.maxEntries = maxEntries;
    }
    private void room() {
        if (weather.size() + air.size() >= maxEntries) throw new MonitoringBudget.Exhausted("MONITOR_COLLECTION_LIMIT");
    }
    public List<WeatherClient.Slot> weather(WeatherKey key, Supplier<List<WeatherClient.Slot>> fetch) {
        if (weather.containsKey(key)) return weather.get(key);
        room(); var value = List.copyOf(fetch.get()); weather.put(key, value); return value;
    }
    public AirQualityClient.Observation air(AirKey key, Supplier<AirQualityClient.Observation> fetch) {
        if (air.containsKey(key)) return air.get(key).orElse(null);
        room(); var value = Optional.ofNullable(fetch.get()); air.put(key, value); return value.orElse(null);
    }
}
