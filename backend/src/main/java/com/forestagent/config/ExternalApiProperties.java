package com.forestagent.config;

import com.forestagent.exception.ApiFailure;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ExternalApiProperties {
    @Value("${KMA_API_KEY:}") private String weatherKey;
    @Value("${AIRKOREA_API_KEY:}") private String airKey;
    @Value("${KAKAO_REST_API_KEY:}") private String kakaoKey;
    @Value("${WEATHER_MAX_AGE_MINUTES:}") private String weatherMaxAge;
    @Value("${AIR_MAX_AGE_MINUTES:}") private String airMaxAge;
    @Value("${WEATHER_PUBLICATION_DELAY_MINUTES:}") private String publicationDelay;

    public String weatherKey() { return weatherKey; }
    public String airKey() { return airKey; }
    public String kakaoKey() { return kakaoKey; }
    public Integer weatherMaxAge() { return minutes(weatherMaxAge, 1, 1440); }
    public Integer airMaxAge() { return minutes(airMaxAge, 1, 1440); }
    public Integer publicationDelay() { return minutes(publicationDelay, 0, 120); }

    private Integer minutes(String value, int minimum, int maximum) {
        if (value.isBlank()) return null;
        try {
            int minutes = Integer.parseInt(value);
            if (minutes < minimum || minutes > maximum) throw new NumberFormatException();
            return minutes;
        } catch (NumberFormatException error) {
            throw ApiFailure.notConfigured("데이터 신선도 정책");
        }
    }

    @Override
    public String toString() { return "ExternalApiProperties[redacted]"; }
}
