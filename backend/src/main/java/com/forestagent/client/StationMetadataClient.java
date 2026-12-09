package com.forestagent.client;

import com.forestagent.config.ExternalApiProperties;
import com.forestagent.exception.ApiFailure;
import com.forestagent.utils.SourceNumbers;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class StationMetadataClient {
    private final ExternalJsonClient http;
    private final ExternalApiProperties config;

    public StationMetadataClient(ExternalJsonClient http, ExternalApiProperties config) {
        this.http = http;
        this.config = config;
    }

    public record Station(String name, String address, String network, String measuredItems,
            BigDecimal latitude, BigDecimal longitude) {}

    public record Result(List<Station> stations, int returnedCount, int excludedCityCount) {}

    public Result fetch(String city) {
        if (!List.of("수원", "안산").contains(city)) throw ApiFailure.badRequest();
        if (config.airKey().isBlank()) throw ApiFailure.notConfigured("에어코리아 측정소정보 API");
        var response = http.get(ExternalJsonClient.Operation.AIR_STATIONS,
                Map.of("serviceKey", config.airKey(), "returnType", "json", "pageNo", "1",
                        "numOfRows", "100", "addr", city), null, ExternalJsonClient.deadline()).path("response");
        if (!"00".equals(response.path("header").path("resultCode").asText())) {
            throw ExternalJsonClient.invalidResponse();
        }
        var body = response.path("body");
        var items = body.path("items");
        if (!items.isArray() || body.path("totalCount").asInt(-1) != items.size() || items.size() > 100) {
            throw ExternalJsonClient.invalidResponse();
        }
        List<Station> stations = new ArrayList<>();
        int excluded = 0;
        for (var item : items) {
            String name = item.path("stationName").asText();
            String address = item.path("addr").asText();
            if (name.isBlank() || name.length() > 80 || address.isBlank() || address.length() > 510) {
                throw ExternalJsonClient.invalidResponse();
            }
            // addr search also matches words such as "연수원". Require the municipality token.
            if (!address.matches("^(?:경기|경기도)\\s+" + city + "시\\s+.+")) {
                excluded++;
                continue;
            }
            // Official service dmX is latitude (37...), dmY is longitude (127...).
            stations.add(new Station(name, address, item.path("mangName").asText(), item.path("item").asText(),
                    SourceNumbers.number(item.path("dmX").asText(), new BigDecimal("-90"), new BigDecimal("90")),
                    SourceNumbers.number(item.path("dmY").asText(), new BigDecimal("-180"), new BigDecimal("180"))));
        }
        return new Result(List.copyOf(stations), items.size(), excluded);
    }
}
