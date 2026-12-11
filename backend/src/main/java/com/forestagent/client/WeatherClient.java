package com.forestagent.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.forestagent.config.ExternalApiProperties;
import com.forestagent.config.ForestSources;
import com.forestagent.exception.ApiFailure;
import com.forestagent.utils.ForecastTime;
import com.forestagent.utils.SourceNumbers;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class WeatherClient {
    public static final String SOURCE = "KMA_VILAGE_FCST";
    private static final Set<String> FIELDS = Set.of("TMP", "REH", "WSD", "PCP", "POP");
    private final ExternalJsonClient http;
    private final ExternalApiProperties config;

    public WeatherClient(ExternalJsonClient http, ExternalApiProperties config) {
        this.http = http;
        this.config = config;
    }

    public record Slot(Instant issuedAt, Instant validAt, BigDecimal temperature, BigDecimal humidity,
            BigDecimal wind, BigDecimal rain, BigDecimal probability, String locationCode, JsonNode evidence) {}

    public List<Slot> fetch(ForestSources.Mapping mapping, Instant issuedAt) {
        return fetch(mapping, issuedAt, null);
    }
    public List<Slot> fetch(ForestSources.Mapping mapping, Instant issuedAt, com.forestagent.service.MonitoringBudget.Plan monitoring) {
        if (monitoring != null) com.forestagent.config.MonitoringExecutionGate.requireApproved();
        if (config.weatherKey().isBlank()) throw ApiFailure.notConfigured("기상청 API");
        long deadline = ExternalJsonClient.deadline();
        String date = DateTimeFormatter.BASIC_ISO_DATE.format(issuedAt.atZone(ForecastTime.KST).toLocalDate());
        String time = DateTimeFormatter.ofPattern("HHmm").format(issuedAt.atZone(ForecastTime.KST));
        Map<Instant, Map<String, String>> grouped = new LinkedHashMap<>();
        int pages = 1;
        int expectedTotal = -1;
        int received = 0;
        for (int page = 1; page <= pages; page++) {
            JsonNode response = http.get(ExternalJsonClient.Operation.WEATHER, Map.of(
                    "serviceKey", config.weatherKey(), "dataType", "JSON", "pageNo", Integer.toString(page),
                    "numOfRows", "1000", "base_date", date, "base_time", time,
                    "nx", mapping.nx().toString(), "ny", mapping.ny().toString()), null, deadline, monitoring).path("response");
            String code = response.path("header").path("resultCode").asText();
            if ("03".equals(code)) return List.of();
            if (!"00".equals(code)) throw ExternalJsonClient.invalidResponse();
            JsonNode body = response.path("body");
            if (!body.path("totalCount").canConvertToInt()) throw ExternalJsonClient.invalidResponse();
            int total = body.path("totalCount").intValue();
            if (total == 0) return List.of();
            if (total < 0 || total > 10000) throw ExternalJsonClient.invalidResponse();
            if (expectedTotal != -1 && expectedTotal != total) throw ExternalJsonClient.invalidResponse();
            expectedTotal = total;
            if (body.path("pageNo").asInt(-1) != page || body.path("numOfRows").asInt(-1) != 1000) {
                throw ExternalJsonClient.invalidResponse();
            }
            pages = (total + 999) / 1000;
            JsonNode items = body.path("items").path("item");
            if (!items.isArray() || items.isEmpty()) throw ExternalJsonClient.invalidResponse();
            received += items.size();
            for (JsonNode item : items) {
                if (!date.equals(item.path("baseDate").asText()) || !time.equals(item.path("baseTime").asText())
                        || item.path("nx").asInt(-1) != mapping.nx() || item.path("ny").asInt(-1) != mapping.ny()) {
                    throw ExternalJsonClient.invalidResponse();
                }
                String category = item.path("category").asText();
                if (!FIELDS.contains(category)) continue;
                Instant validAt = ForecastTime.parse(item.path("fcstDate").asText(), item.path("fcstTime").asText());
                Map<String, String> values = grouped.computeIfAbsent(validAt, ignored -> new LinkedHashMap<>());
                String value = item.path("fcstValue").asText("");
                String previous = values.putIfAbsent(category, value);
                if (previous != null && !previous.equals(value)) throw ExternalJsonClient.invalidResponse();
            }
        }
        if (received != expectedTotal) throw ExternalJsonClient.invalidResponse();
        List<Slot> slots = new ArrayList<>();
        grouped.forEach((validAt, values) -> {
            ObjectNode evidence = JsonNodeFactory.instance.objectNode();
            evidence.put("source", SOURCE);
            String rain = values.get("PCP");
            String wind = values.get("WSD");
            boolean qualitative = ForecastTime.qualitativeForecast(issuedAt, validAt);
            evidence.put("valueKind", qualitative ? "QUALITATIVE_RANGE" : "QUANTITATIVE");
            evidence.put("windText", wind != null && wind.matches("[0-9.]{1,20}") ? wind : "MISSING_OR_UNRECOGNIZED");
            evidence.put("rainText", rain != null && rain.matches("[0-9. ~mM미만이상강수없음]{1,30}")
                    ? rain : "MISSING_OR_UNRECOGNIZED");
            slots.add(new Slot(issuedAt, validAt,
                    SourceNumbers.number(values.get("TMP"), new BigDecimal("-9999.99"), new BigDecimal("9999.99")),
                    SourceNumbers.number(values.get("REH"), BigDecimal.ZERO, new BigDecimal("100")),
                    qualitative ? null : SourceNumbers.number(wind, BigDecimal.ZERO, new BigDecimal("99999.99")),
                    qualitative ? null : SourceNumbers.rain(rain),
                    SourceNumbers.number(values.get("POP"), BigDecimal.ZERO, new BigDecimal("100")),
                    mapping.nx() + "," + mapping.ny(), evidence));
        });
        return slots;
    }
}
