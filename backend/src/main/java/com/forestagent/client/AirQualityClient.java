package com.forestagent.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.forestagent.config.ExternalApiProperties;
import com.forestagent.exception.ApiFailure;
import com.forestagent.utils.ForecastTime;
import com.forestagent.utils.SourceNumbers;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class AirQualityClient {
    public static final String SOURCE = "AIRKOREA_STATION";
    private final ExternalJsonClient http;
    private final ExternalApiProperties config;

    public AirQualityClient(ExternalJsonClient http, ExternalApiProperties config) {
        this.http = http;
        this.config = config;
    }

    public record Observation(String stationName, Instant observedAt, BigDecimal pm10, BigDecimal pm25) {}

    public Observation fetch(String stationName) {
        if (config.airKey().isBlank()) throw ApiFailure.notConfigured("에어코리아 API");
        JsonNode response = http.get(ExternalJsonClient.Operation.AIR, Map.of(
                "serviceKey", config.airKey(), "returnType", "json", "pageNo", "1", "numOfRows", "24",
                "stationName", stationName, "dataTerm", "DAILY", "ver", "1.5"),
                null, ExternalJsonClient.deadline()).path("response");
        String code = response.path("header").path("resultCode").asText();
        if ("03".equals(code)) return null;
        if (!"00".equals(code)) throw ExternalJsonClient.invalidResponse();
        JsonNode items = response.path("body").path("items");
        if (!items.isArray()) throw ExternalJsonClient.invalidResponse();
        Observation latest = null;
        for (JsonNode item : items) {
            String reportedStation = item.path("stationName").asText(stationName);
            if (!stationName.equals(reportedStation)) throw ExternalJsonClient.invalidResponse();
            Instant observed;
            try {
                observed = LocalDateTime.parse(item.path("dataTime").asText(),
                        DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(
                                java.time.format.ResolverStyle.STRICT)).atZone(ForecastTime.KST).toInstant();
            } catch (DateTimeParseException error) {
                throw ExternalJsonClient.invalidResponse();
            }
            BigDecimal pm10 = item.path("pm10Flag").asText("").isBlank()
                    ? SourceNumbers.number(item.path("pm10Value").asText(), BigDecimal.ZERO, new BigDecimal("999999.99")) : null;
            BigDecimal pm25 = item.path("pm25Flag").asText("").isBlank()
                    ? SourceNumbers.number(item.path("pm25Value").asText(), BigDecimal.ZERO, new BigDecimal("999999.99")) : null;
            if (latest == null || latest.observedAt().isBefore(observed)) {
                latest = new Observation(stationName, observed, pm10, pm25);
            }
        }
        return latest;
    }
}
