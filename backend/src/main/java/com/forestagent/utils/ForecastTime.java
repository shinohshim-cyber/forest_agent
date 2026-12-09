package com.forestagent.utils;

import com.forestagent.client.ExternalJsonClient;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

public final class ForecastTime {
    public static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private ForecastTime() {}

    public static Instant latestIssue(Instant now, int delayMinutes) {
        ZonedDateTime available = now.atZone(KST).minusMinutes(delayMinutes);
        for (int day = 0; day < 2; day++) {
            LocalDate date = available.toLocalDate().minusDays(day);
            for (int hour = 23; hour >= 2; hour -= 3) {
                ZonedDateTime candidate = date.atTime(hour, 0).atZone(KST);
                if (!candidate.isAfter(available)) return candidate.toInstant();
            }
        }
        throw ExternalJsonClient.invalidResponse();
    }

    public static Instant parse(String date, String time) {
        try {
            if (!date.matches("[0-9]{8}") || !time.matches("[0-9]{4}")) {
                throw ExternalJsonClient.invalidResponse();
            }
            LocalDate day = LocalDate.parse(date, DateTimeFormatter.BASIC_ISO_DATE);
            LocalDateTime value = time.equals("2400") ? day.plusDays(1).atStartOfDay()
                    : day.atTime(LocalTime.of(Integer.parseInt(time.substring(0, 2)),
                            Integer.parseInt(time.substring(2, 4))));
            return value.atZone(KST).toInstant();
        } catch (java.time.DateTimeException | NumberFormatException error) {
            throw ExternalJsonClient.invalidResponse();
        }
    }
}
