package com.forestagent.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.forestagent.ForestAgentApplication;
import com.forestagent.client.AirQualityClient;
import com.forestagent.client.ExternalJsonClient;
import com.forestagent.client.StationMetadataClient;
import com.forestagent.client.WeatherClient;
import com.forestagent.config.ExternalApiProperties;
import com.forestagent.config.ForestSources;
import com.forestagent.exception.ApiFailure;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

/** Manual provider probe using official documentation examples; no forest mapping or DB writes. */
public final class ExternalApiPreflight {
    private static final ObjectMapper JSON = com.fasterxml.jackson.databind.json.JsonMapper.builder()
            .enable(com.fasterxml.jackson.core.json.JsonWriteFeature.ESCAPE_NON_ASCII).build();
    private ExternalApiPreflight() {}

    public static void main(String[] args) throws Exception {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("purpose", "PROVIDER_CONNECTIVITY_ONLY_NOT_FOREST_DATA");
        report.put("databaseAccess", false);
        try (var context = new SpringApplicationBuilder(ForestAgentApplication.class)
                .web(WebApplicationType.NONE).profiles("bootstrap")
                .properties("logging.level.root=OFF", "spring.main.banner-mode=off").run()) {
            var config = context.getBean(ExternalApiProperties.class);
            report.put("weatherKeyConfigured", !config.weatherKey().isBlank());
            report.put("airKeyConfigured", !config.airKey().isBlank());
            if (args.length == 1 && "--mapping-evidence".equals(args[0])) {
                // Explicit reviewed candidates only. Never activates forest_sources.yml or persistence services.
                var candidates = java.util.List.of(
                        new ForestSources.Mapping(61, 121, "신풍동", null, null, null),
                        new ForestSources.Mapping(58, 121, "부곡동1", null, null, null));
                var checks = new java.util.ArrayList<Map<String, Object>>();
                Instant issue = ForecastTime.latestIssue(Instant.now().minus(Duration.ofHours(3)), 0);
                for (int i = 0; i < candidates.size(); i++) {
                    var mapping = candidates.get(i);
                    Map<String, Object> check = new LinkedHashMap<>();
                    check.put("forestId", Integer.toString(i + 1));
                    check.put("purpose", "UNAPPROVED_MAPPING_CANDIDATE_READ_ONLY");
                    check.put("grid", mapping.nx() + "," + mapping.ny());
                    check.put("station", mapping.stationName());
                    check.put("issuedAt", issue.toString());
                    try {
                        var slots = context.getBean(WeatherClient.class).fetch(mapping, issue);
                        check.put("weatherStatus", slots.isEmpty() ? "EMPTY" : "PARSED");
                        check.put("weatherSlotCount", slots.size());
                        check.put("qualitativeSlotCount", slots.stream().filter(s ->
                                "QUALITATIVE_RANGE".equals(s.evidence().path("valueKind").asText())).count());
                    } catch (ApiFailure error) { check.put("weatherCode", error.getCode()); }
                    try {
                        var air = context.getBean(AirQualityClient.class).fetch(mapping.stationName());
                        check.put("airStatus", air == null ? "EMPTY" : "PARSED");
                        if (air != null) {
                            check.put("observedAt", air.observedAt().toString());
                            check.put("pm10Available", air.pm10() != null);
                            check.put("pm25Available", air.pm25() != null);
                        }
                    } catch (ApiFailure error) { check.put("airCode", error.getCode()); }
                    checks.add(check);
                }
                report.put("mappingCandidateChecks", checks);
                report.put("activeMappingChanged", false);
                report.put("checkedAt", Instant.now().toString());
                System.out.println(JSON.writeValueAsString(report));
                return;
            }
            if (args.length == 1 && "--station-evidence".equals(args[0])) {
                Map<String, Object> cities = new LinkedHashMap<>();
                for (String city : java.util.List.of("수원", "안산")) {
                    try {
                        var result = context.getBean(StationMetadataClient.class).fetch(city);
                        cities.put(city, Map.of("status", "PARSED", "stations", result.stations(),
                                "returnedCount", result.returnedCount(), "excludedCityCount", result.excludedCityCount()));
                    } catch (ApiFailure error) {
                        Map<String, Object> failure = new LinkedHashMap<>();
                        failure.put("status", "FAILED");
                        failure.put("code", error.getCode());
                        if (error instanceof ExternalJsonClient.AuthenticationFailure authentication) {
                            failure.put("upstreamStatus", authentication.upstreamStatus());
                            failure.put("providerReason", authentication.providerReason());
                        }
                        cities.put(city, failure);
                    }
                }
                report.put("stationEvidence", cities);
                report.put("source", "https://www.data.go.kr/data/15073877/openapi.do");
                report.put("checkedAt", Instant.now().toString());
                System.out.println(JSON.writeValueAsString(report));
                return;
            }
            if (args.length == 1 && "--weather-diagnostic".equals(args[0])) {
                Instant issue = ForecastTime.latestIssue(Instant.now().minus(Duration.ofHours(3)), 0);
                var issued = issue.atZone(ForecastTime.KST);
                String date = java.time.format.DateTimeFormatter.BASIC_ISO_DATE.format(issued.toLocalDate());
                String time = java.time.format.DateTimeFormatter.ofPattern("HHmm").format(issued);
                try {
                    var response = context.getBean(ExternalJsonClient.class).get(ExternalJsonClient.Operation.WEATHER,
                            Map.of("serviceKey", config.weatherKey(), "dataType", "JSON", "pageNo", "1",
                                    "numOfRows", "1000", "base_date", date, "base_time", time, "nx", "55", "ny", "127"),
                            null, ExternalJsonClient.deadline()).path("response");
                    var evidence = new java.util.ArrayList<Map<String, String>>();
                    for (var item : response.path("body").path("items").path("item")) {
                        String category = item.path("category").asText();
                        if (!java.util.Set.of("WSD", "PCP").contains(category)) continue;
                        String day = item.path("fcstDate").asText();
                        String hour = item.path("fcstTime").asText();
                        String value = item.path("fcstValue").asText();
                        if (day.matches("[0-9]{8}") && hour.matches("[0-9]{4}")) {
                            evidence.add(Map.of("category", category, "date", day, "time", hour,
                                    "valueKind", ForecastTime.qualitativeForecast(issue, ForecastTime.parse(day, hour))
                                            ? "QUALITATIVE_RANGE" : "QUANTITATIVE",
                                    "value", value.matches("[0-9. ~mM미만이상강수없음]{1,30}") ? value : "NON_NUMERIC_OR_RANGE"));
                        }
                    }
                    report.put("issuedAt", issue.toString());
                    report.put("firstPageEvidence", evidence);
                } catch (ApiFailure error) { report.put("code", error.getCode()); }
                report.put("checkedAt", Instant.now().toString());
                System.out.println(JSON.writeValueAsString(report));
                return;
            }
            if (args.length == 1 && "--air-diagnostic".equals(args[0])) {
                try {
                    var response = context.getBean(ExternalJsonClient.class).get(ExternalJsonClient.Operation.AIR,
                            Map.of("serviceKey", config.airKey(), "returnType", "json", "pageNo", "1",
                                    "numOfRows", "24", "stationName", "종로구", "dataTerm", "DAILY", "ver", "1.5"),
                            null, ExternalJsonClient.deadline()).path("response");
                    Map<String, Object> diagnostic = new LinkedHashMap<>();
                    String code = response.path("header").path("resultCode").asText();
                    diagnostic.put("providerCode", code.matches("[0-9]{1,3}") ? code : "UNRECOGNIZED");
                    var items = response.path("body").path("items");
                    diagnostic.put("itemsArray", items.isArray());
                    diagnostic.put("itemCount", items.size());
                    var times = new java.util.ArrayList<String>();
                    if (items.isArray()) for (var item : items) {
                        String time = item.path("dataTime").asText();
                        times.add(time.matches("[0-9]{4}-[0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2}")
                                ? time : "UNRECOGNIZED");
                    }
                    diagnostic.put("dataTimes", times);
                    report.put("airDiagnostic", diagnostic);
                } catch (ApiFailure error) {
                    report.put("airDiagnostic", Map.of("code", error.getCode()));
                }
                report.put("checkedAt", Instant.now().toString());
                System.out.println(JSON.writeValueAsString(report));
                return;
            }
            Map<String, Object> weather = new LinkedHashMap<>();
            weather.put("grid", "55,127");
            weather.put("gridSource", "https://www.data.go.kr/data/15084084/openapi.do");
            // Deliberately probe a prior issue; this is not a production publication-delay policy.
            Instant issue = ForecastTime.latestIssue(Instant.now().minus(Duration.ofHours(3)), 0);
            weather.put("issuedAt", issue.toString());
            try {
                var mapping = new ForestSources.Mapping(55, 127, null, null, null, null);
                var slots = context.getBean(WeatherClient.class).fetch(mapping, issue);
                weather.put("status", slots.isEmpty() ? "EMPTY" : "PARSED");
                weather.put("slotCount", slots.size());
                if (!slots.isEmpty()) {
                    weather.put("firstValidAt", slots.getFirst().validAt().toString());
                    weather.put("lastValidAt", slots.getLast().validAt().toString());
                    weather.put("temperatureCount", slots.stream().filter(s -> s.temperature() != null).count());
                    weather.put("humidityCount", slots.stream().filter(s -> s.humidity() != null).count());
                    weather.put("windCount", slots.stream().filter(s -> s.wind() != null).count());
                    weather.put("rainCount", slots.stream().filter(s -> s.rain() != null).count());
                    weather.put("probabilityCount", slots.stream().filter(s -> s.probability() != null).count());
                    weather.put("qualitativeSlotCount", slots.stream().filter(s ->
                            "QUALITATIVE_RANGE".equals(s.evidence().path("valueKind").asText())).count());
                }
            } catch (ApiFailure error) {
                weather.put("status", "FAILED");
                weather.put("code", error.getCode());
            }
            report.put("weather", weather);
            Map<String, Object> air = new LinkedHashMap<>();
            air.put("station", "JONGNO_GU_DOCUMENTATION_EXAMPLE");
            air.put("stationSource", "https://www.data.go.kr/data/15073861/openapi.do");
            try {
                var observation = context.getBean(AirQualityClient.class).fetch("종로구");
                air.put("status", observation == null ? "EMPTY" : "PARSED");
                if (observation != null) {
                    air.put("observedAt", observation.observedAt().toString());
                    air.put("pm10Available", observation.pm10() != null);
                    air.put("pm25Available", observation.pm25() != null);
                }
            } catch (ApiFailure error) {
                air.put("status", "FAILED");
                air.put("code", error.getCode());
            }
            report.put("air", air);
        } catch (Exception error) {
            report.put("status", "PROBE_SETUP_FAILED");
        }
        report.put("checkedAt", Instant.now().toString());
        System.out.println(JSON.writeValueAsString(report));
    }
}
