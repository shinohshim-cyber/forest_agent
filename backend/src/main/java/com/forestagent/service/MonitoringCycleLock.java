package com.forestagent.service;

import java.util.concurrent.atomic.AtomicBoolean;

/** One JVM only; deliberately does not claim a distributed lease. */
public final class MonitoringCycleLock {
    private final AtomicBoolean held = new AtomicBoolean();
    public Lease enter() {
        if (!held.compareAndSet(false, true)) throw new MonitoringBudget.Exhausted("MONITOR_CYCLE_BUSY");
        return new Lease();
    }
    public final class Lease implements AutoCloseable {
        private boolean closed;
        private Lease() {}
        public synchronized void close() { if (!closed) { closed = true; held.set(false); } }
    }
}
