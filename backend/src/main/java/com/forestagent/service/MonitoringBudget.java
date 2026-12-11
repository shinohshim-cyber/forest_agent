package com.forestagent.service;

import java.time.Duration;
import java.util.EnumMap;
import java.util.function.LongSupplier;

/** Pure per-cycle limits. Values must be explicitly supplied after runtime approval; no defaults. */
public final class MonitoringBudget {
    public enum Rows { SNAPSHOT, ANALYSIS, LOG }
    public record Limits(int targets, Duration cycle, Duration plan, Duration storageReserve, int httpAttempts,
            int snapshotRows, int analysisRows, int logRows) {
        public Limits {
            if (targets < 1 || targets > 100 || httpAttempts < 1 || snapshotRows < 1 || analysisRows < 1 || logRows < 1
                    || cycle == null || plan == null || storageReserve == null || cycle.isNegative() || cycle.isZero()
                    || cycle.compareTo(Duration.ofHours(1)) > 0 || plan.isNegative() || plan.isZero() || plan.compareTo(cycle) > 0
                    || storageReserve.isNegative() || storageReserve.isZero() || storageReserve.compareTo(plan) >= 0)
                throw new IllegalArgumentException("Invalid monitoring limits");
        }
    }
    public static final class Exhausted extends RuntimeException {
        private final String code;
        public Exhausted(String code) { super(code); this.code = code; }
        public String code() { return code; }
    }
    private final Limits limits;
    private final LongSupplier clock;
    private final long deadline;
    private final MonitoringTrial trial;
    private final EnumMap<Rows, Integer> rows = new EnumMap<>(Rows.class);
    private final EnumMap<MonitoringTrial.Supplier, Integer> supplierAttempts = new EnumMap<>(MonitoringTrial.Supplier.class);
    private int targets;
    private int attempts;
    public MonitoringBudget(Limits limits) { this(limits, System::nanoTime); }
    public MonitoringBudget(Limits limits, LongSupplier clock) {
        this(limits, clock, null);
    }
    public MonitoringBudget(Limits limits, MonitoringTrial trial) { this(limits, System::nanoTime, trial); }
    private MonitoringBudget(Limits limits, LongSupplier clock, MonitoringTrial trial) {
        this.limits = java.util.Objects.requireNonNull(limits); this.clock = java.util.Objects.requireNonNull(clock);
        this.trial = trial;
        long allowance = trial == null ? limits.cycle().toNanos() : Math.min(limits.cycle().toNanos(), trial.remaining().toNanos());
        deadline = clock.getAsLong() + allowance;
        for (Rows kind : Rows.values()) rows.put(kind, 0);
        for (var kind : MonitoringTrial.Supplier.values()) supplierAttempts.put(kind, 0);
    }
    public synchronized Plan beginPlan() {
        check();
        if (targets >= limits.targets()) throw new Exhausted("MONITOR_TARGET_LIMIT");
        long remaining = deadline - clock.getAsLong();
        if (remaining <= limits.storageReserve().toNanos()) throw new Exhausted("MONITOR_DEADLINE");
        targets++;
        return new Plan(clock.getAsLong() + Math.min(remaining, limits.plan().toNanos()));
    }
    public synchronized void check() {
        if (trial != null) trial.checkActive();
        if (Thread.currentThread().isInterrupted() || clock.getAsLong() - deadline >= 0) throw new Exhausted("MONITOR_DEADLINE");
    }
    public synchronized int httpAttempts() { return attempts; }
    public synchronized int rowAttempts(Rows kind) { return rows.get(kind); }
    public int targetLimit() { return limits.targets(); }
    public final class Plan {
        private final long end;
        private Plan(long end) { this.end = end; }
        public long storageDeadline() { return end; }
        public Duration workRemaining() {
            checkWork();
            return Duration.ofNanos(Math.min(deadline - clock.getAsLong(), end - clock.getAsLong()) - limits.storageReserve().toNanos());
        }
        public void checkWork() {
            MonitoringBudget.this.check();
            if (end - clock.getAsLong() <= limits.storageReserve().toNanos()) throw new Exhausted("MONITOR_DEADLINE");
        }
        public void checkStorage() {
            MonitoringBudget.this.check();
            if (clock.getAsLong() - end >= 0) throw new Exhausted("MONITOR_DEADLINE");
        }
        public void beforeHttp() { beforeHttp(null); }
        public void beforeHttp(MonitoringTrial.Supplier supplier) {
            synchronized (MonitoringBudget.this) {
                checkWork();
                if (attempts >= limits.httpAttempts()) throw new Exhausted("MONITOR_HTTP_LIMIT");
                if (trial != null) {
                    if (supplier == null) throw new Exhausted("MONITOR_SUPPLIER_NOT_ALLOWED");
                    int cap = supplier == MonitoringTrial.Supplier.WEATHER ? trial.settings().weatherCycleHttp() : trial.settings().airCycleHttp();
                    if (supplierAttempts.get(supplier) >= cap) throw new Exhausted("MONITOR_SUPPLIER_CYCLE_LIMIT");
                    trial.beforeHttp(supplier);
                    supplierAttempts.put(supplier, supplierAttempts.get(supplier) + 1);
                }
                attempts++;
            }
        }
        public void reserveRows(Rows kind, int count) {
            synchronized (MonitoringBudget.this) {
                checkStorage();
                int cap = switch (kind) { case SNAPSHOT -> limits.snapshotRows(); case ANALYSIS -> limits.analysisRows(); case LOG -> limits.logRows(); };
                if (count < 0 || count > cap - rows.get(kind)) throw new Exhausted("MONITOR_ROW_LIMIT");
                if (trial != null) trial.reserveRows(kind, count);
                rows.put(kind, rows.get(kind) + count);
            }
        }
    }
}
