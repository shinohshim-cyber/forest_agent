package com.forestagent.utils;

import com.forestagent.exception.ApiFailure;
import java.time.Duration;
import java.time.OffsetDateTime;

public final class RequestValues {
    private RequestValues() {}

    public static long id(String value) {
        if (value == null || !value.matches("[1-9][0-9]{0,18}")) throw ApiFailure.badRequest();
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException error) {
            throw ApiFailure.badRequest();
        }
    }

    public static void page(int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw ApiFailure.badRequest();
    }

    public static String query(String value, boolean required) {
        String query = value == null ? "" : value.strip();
        if (query.length() > 100 || (required && query.isEmpty())) throw ApiFailure.badRequest();
        return query;
    }

    public static void period(OffsetDateTime from, OffsetDateTime to) {
        if (from == null || to == null || !from.isBefore(to)
                || Duration.between(from, to).compareTo(Duration.ofHours(72)) > 0) {
            throw ApiFailure.badRequest();
        }
    }
}
