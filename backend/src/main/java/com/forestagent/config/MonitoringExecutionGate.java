package com.forestagent.config;

/** Activation requires a separately approved release; no environment flag opens this gate. */
public final class MonitoringExecutionGate {
    private MonitoringExecutionGate() {}
    public static boolean allowed() { return false; }
    public static void requireApproved() {
        throw new IllegalStateException("MONITORING_EXECUTION_NOT_APPROVED");
    }
}
