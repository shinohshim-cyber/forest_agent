package com.forestagent.service;

import com.forestagent.config.MonitoringSettings;
import java.time.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Single-process trial counters. The scheduler owns all starts; no public start/stop API. */
public final class MonitoringTrial {
    public enum Supplier { WEATHER, AIR }
    private final MonitoringSettings settings;
    private final Clock clock;
    private final BooleanSupplier stopRequested;
    private final EnumMap<MonitoringBudget.Rows, Integer> rows = new EnumMap<>(MonitoringBudget.Rows.class);
    private final EnumMap<Supplier, Integer> http = new EnumMap<>(Supplier.class);
    private int cycles;
    private int attempts;
    private boolean active;
    private boolean registered;
    private String state;
    private String stopReason;
    private Instant nextAt;
    public MonitoringTrial(MonitoringSettings settings, Clock clock, BooleanSupplier stopRequested) {
        this.settings = settings; this.clock = clock; this.stopRequested = stopRequested;
        state = settings.enabled() ? "PREPARED" : "DISABLED";
        for (var kind : MonitoringBudget.Rows.values()) rows.put(kind, 0);
        for (var kind : Supplier.values()) http.put(kind, 0);
    }
    public MonitoringSettings settings() { return settings; }
    public synchronized boolean allowed() {
        refresh(); return settings.enabled() && registered && stopReason == null && !clock.instant().isBefore(settings.startsAt());
    }
    public synchronized void registered() {
        if (!settings.enabled() || registered) throw new IllegalStateException("MONITOR_TIMER_NOT_AVAILABLE");
        refresh(); if (stopReason != null) throw new IllegalStateException("MONITOR_TRIAL_ENDED");
        registered = true; state = "WAITING";
        nextAt = clock.instant().plus(settings.initialDelay());
        if (nextAt.isBefore(settings.startsAt())) nextAt = settings.startsAt();
        if (!nextAt.isBefore(settings.endsAt())) { stop("NO_EXECUTION_WINDOW"); throw new IllegalStateException("MONITOR_TRIAL_ENDED"); }
    }
    public synchronized boolean beginCycle() {
        refresh();
        if (!registered || !allowed() || active || nextAt == null || clock.instant().isBefore(nextAt)) return false;
        if (cycles >= settings.maxCycles()) { stop("MAX_CYCLES"); return false; }
        cycles++; active = true; state = "RUNNING"; nextAt = null; return true;
    }
    public synchronized void finishCycle(String errorCode) {
        active = false; refresh();
        if (errorCode != null) stop(errorCode); // Fail closed, including source/version/budget failures.
        if (stopReason == null && cycles >= settings.maxCycles()) stop("MAX_CYCLES");
        if (stopReason == null) {
            nextAt = clock.instant().plus(settings.interval());
            if (!nextAt.isBefore(settings.endsAt())) stop("END_TIME"); else state = "WAITING";
        }
    }
    public synchronized void checkActive() {
        refresh();
        if (!active || !allowed()) throw new MonitoringBudget.Exhausted("MONITOR_TRIAL_STOPPED");
    }
    public synchronized Duration remaining() { checkActive(); return Duration.between(clock.instant(), settings.endsAt()); }
    public synchronized void beforeHttp(Supplier supplier) {
        checkActive(); int cap = supplier == Supplier.WEATHER ? settings.weatherHttp() : settings.airHttp();
        if (attempts >= settings.trialHttp() || http.get(supplier) >= cap) {
            stop("HTTP_TRIAL_LIMIT"); throw new MonitoringBudget.Exhausted("MONITOR_HTTP_TRIAL_LIMIT");
        }
        attempts++; http.put(supplier, http.get(supplier) + 1);
    }
    public synchronized void reserveRows(MonitoringBudget.Rows kind, int count) {
        checkActive(); int cap = switch (kind) {
            case SNAPSHOT -> settings.trialSnapshots(); case ANALYSIS -> settings.trialAnalyses(); case LOG -> settings.trialLogs();
        };
        if (count < 0 || count > cap - rows.get(kind)) {
            stop("ROW_TRIAL_LIMIT"); throw new MonitoringBudget.Exhausted("MONITOR_ROW_TRIAL_LIMIT");
        }
        rows.put(kind, rows.get(kind) + count);
    }
    public synchronized void stop(String reason) {
        if (stopReason == null) stopReason = reason;
        state = "MAX_CYCLES".equals(stopReason) ? "COMPLETED" : "END_TIME".equals(stopReason) ? "EXPIRED" : "STOPPED"; nextAt = null;
    }
    public synchronized void unregistered() { registered = false; }
    private void refresh() {
        if (!settings.enabled() || stopReason != null) return;
        if (stopRequested.getAsBoolean()) stop("STOP_REQUESTED");
        else if (!clock.instant().isBefore(settings.endsAt())) stop("END_TIME");
    }
    public synchronized Snapshot snapshot() {
        refresh(); return new Snapshot(state, registered, nextAt, settings.endsAt(), cycles, attempts,
                http.get(Supplier.WEATHER), http.get(Supplier.AIR), rows.get(MonitoringBudget.Rows.SNAPSHOT),
                rows.get(MonitoringBudget.Rows.ANALYSIS), rows.get(MonitoringBudget.Rows.LOG), stopReason, active);
    }
    public record Snapshot(String state, boolean timerRegistered, Instant nextAt, Instant endsAt, int cyclesStarted,
            int httpAttempts, int weatherHttpAttempts, int airHttpAttempts, int snapshotRowsReserved,
            int analysisRowsReserved, int logRowsReserved, String stopReason, boolean active) {}
}
