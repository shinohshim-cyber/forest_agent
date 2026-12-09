package com.forestagent.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.forestagent.config.ExternalApiProperties;
import com.forestagent.dto.MapPlaceDto;
import com.forestagent.dto.MapSearchDto;
import com.forestagent.exception.ApiFailure;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class KakaoLocalClient {
    private final ExternalJsonClient http;
    private final ExternalApiProperties config;

    public KakaoLocalClient(ExternalJsonClient http, ExternalApiProperties config) {
        this.http = http;
        this.config = config;
    }

    public MapSearchDto search(String query) {
        if (config.kakaoKey().isBlank()) throw ApiFailure.notConfigured("Kakao Local API");
        JsonNode result = http.get(ExternalJsonClient.Operation.LOCAL,
                Map.of("query", query, "page", "1", "size", "15"),
                "KakaoAK " + config.kakaoKey(), ExternalJsonClient.deadline());
        if (!result.path("documents").isArray() || !result.path("meta").isObject()) {
            throw ExternalJsonClient.invalidResponse();
        }
        var places = new ArrayList<MapPlaceDto>();
        for (JsonNode item : result.path("documents")) {
            try {
                double longitude = Double.parseDouble(item.path("x").asText());
                double latitude = Double.parseDouble(item.path("y").asText());
                if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                        || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180
                        || item.path("id").asText().isBlank() || item.path("place_name").asText().isBlank()) {
                    throw ExternalJsonClient.invalidResponse();
                }
                places.add(new MapPlaceDto(item.path("id").asText(), item.path("place_name").asText(),
                        item.path("address_name").asText(), latitude, longitude, item.path("place_url").asText()));
            } catch (NumberFormatException error) {
                throw ExternalJsonClient.invalidResponse();
            }
        }
        long total = result.path("meta").path("total_count").asLong(-1);
        if (total < 0 || !result.path("meta").path("is_end").isBoolean()) throw ExternalJsonClient.invalidResponse();
        return new MapSearchDto(places, total, !result.path("meta").path("is_end").asBoolean(),
                "KAKAO_LOCAL", Instant.now());
    }
}
