package com.forestagent.utils;

import java.math.BigDecimal;

/** WGS84 decimal degrees; independent of the two-decimal environmental DB fields. */
public final class Coordinates {
    private Coordinates() {}

    public static BigDecimal latitude(String raw) { return decimal(raw, 90); }
    public static BigDecimal longitude(String raw) { return decimal(raw, 180); }

    private static BigDecimal decimal(String raw, int limit) {
        if (raw == null || raw.length() > 32 || !raw.matches("-?[0-9]+(\\.[0-9]+)?")) return null;
        BigDecimal value = new BigDecimal(raw);
        return value.abs().compareTo(BigDecimal.valueOf(limit)) <= 0 ? value : null;
    }
}
