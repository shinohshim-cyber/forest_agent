package com.forestagent.config;

import java.time.Duration;
import java.time.Instant;

/** Display reference only. Never configures collection or proves provider freshness. */
public final class SavedEnvironmentReferencePolicy {
    public static final String VERSION = "saved-env-view-v1";
    public static final int PUBLICATION_DELAY_MINUTES = 10;
    private SavedEnvironmentReferencePolicy() {}

    public static String freshness(Instant at, Instant fetched, Instant now, boolean sample, int minutes) {
        if (sample) return "SAMPLE_NOT_CURRENT";
        if (at == null || fetched == null) return "UNKNOWN";
        if (at.isAfter(now) || fetched.isAfter(now)) return "INVALID_TIME";
        return Duration.between(at, now).compareTo(Duration.ofMinutes(minutes)) > 0
                ? "STALE" : "WITHIN_REFERENCE_AGE";
    }

    public static Long age(Instant at, Instant now) {
        return at == null ? null : Duration.between(at, now).toMinutes();
    }
}
