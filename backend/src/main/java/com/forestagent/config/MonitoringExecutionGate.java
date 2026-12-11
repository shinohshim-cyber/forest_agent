package com.forestagent.config;

/** Closed until Spring binds an explicitly validated trial. No public execution endpoint. */
public final class MonitoringExecutionGate {
    private MonitoringExecutionGate() {}
    private static volatile java.util.function.BooleanSupplier permission = () -> false;
    static void bind(java.util.function.BooleanSupplier value) { permission = value; }
    static void reset() { permission = () -> false; }
    public static boolean allowed() { return permission.getAsBoolean(); }
    public static void requireApproved() {
        if (!allowed()) throw new IllegalStateException("MONITORING_EXECUTION_NOT_APPROVED");
    }
}
