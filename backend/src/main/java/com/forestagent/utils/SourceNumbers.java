package com.forestagent.utils;

import java.math.BigDecimal;

public final class SourceNumbers {
    private SourceNumbers() {}

    public static BigDecimal number(String raw, BigDecimal minimum, BigDecimal maximum) {
        if (raw == null || !raw.matches("-?[0-9]+(\\.[0-9]+)?")) return null;
        try {
            BigDecimal value = new BigDecimal(raw);
            if (value.scale() > 2 || value.precision() > 8
                    || (minimum != null && value.compareTo(minimum) < 0)
                    || (maximum != null && value.compareTo(maximum) > 0)) return null;
            return value;
        } catch (NumberFormatException error) {
            return null;
        }
    }

    public static BigDecimal rain(String raw) {
        if ("강수없음".equals(raw)) return BigDecimal.ZERO;
        if (raw == null) return null;
        return number(raw.replaceFirst("(?i)mm$", "").strip(), BigDecimal.ZERO, new BigDecimal("999999.99"));
    }
}
