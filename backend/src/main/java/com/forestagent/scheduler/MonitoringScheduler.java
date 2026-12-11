package com.forestagent.scheduler;

import com.forestagent.service.MonitoringCoordinator;
import com.forestagent.service.MonitoringTrial;
import java.nio.channels.*;
import java.nio.file.*;
import java.time.*;
import java.util.concurrent.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Exists only for an explicit enabled R2 configuration. Never registered by default. */
@Component
@Profile("db")
@ConditionalOnProperty(name = "forest.monitor.enabled", havingValue = "true")
public class MonitoringScheduler {
    private final MonitoringTrial trial;
    private final MonitoringCoordinator coordinator;
    private ScheduledExecutorService executor;
    private ScheduledFuture<?> recurring;
    private ScheduledFuture<?> endTask;
    private ScheduledFuture<?> controlTask;
    private FileChannel processChannel;
    private FileLock processLock;
    public MonitoringScheduler(MonitoringTrial trial, MonitoringCoordinator coordinator) {
        this.trial = trial; this.coordinator = coordinator;
    }
    @EventListener(ApplicationReadyEvent.class)
    public synchronized void start() {
        if (executor != null) throw new IllegalStateException("MONITOR_TIMER_ALREADY_REGISTERED");
        try {
            // Retain this dated marker after shutdown/crash; no same-day restart in this release.
            Path root = trial.settings().workspace().toRealPath();
            Path directory = root.resolve(".runtime/monitoring");
            Files.createDirectories(directory);
            if (!directory.toRealPath().startsWith(root)) throw new IllegalStateException("MONITOR_STATE_PATH_REJECTED");
            processChannel = FileChannel.open(directory.resolve("process.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            processLock = processChannel.tryLock();
            if (processLock == null) throw new IllegalStateException("MONITOR_PROCESS_ALREADY_RUNNING");
            if (Files.exists(directory.resolve("STOP"))) throw new IllegalStateException("MONITOR_STOP_REQUESTED");
            String day = trial.settings().startsAt().atZone(ZoneId.of("Asia/Seoul")).toLocalDate().toString();
            Files.createFile(directory.resolve(day + ".claimed"));
            trial.registered();
            executor = Executors.newScheduledThreadPool(2, Thread.ofPlatform().name("forest-monitor-", 0).factory());
            long delay = Math.max(1, Duration.between(Instant.now(), trial.snapshot().nextAt()).toMillis() + 1);
            recurring = executor.scheduleWithFixedDelay(this::tick, delay, trial.settings().interval().toMillis(), TimeUnit.MILLISECONDS);
            long endDelay = Math.max(1, Duration.between(Instant.now(), trial.settings().endsAt()).toMillis());
            endTask = executor.schedule(() -> halt("END_TIME"), endDelay, TimeUnit.MILLISECONDS);
            controlTask = executor.scheduleWithFixedDelay(() -> {
                if (trial.snapshot().stopReason() != null) halt(trial.snapshot().stopReason());
            }, 1, 1, TimeUnit.SECONDS);
        } catch (Exception error) {
            halt("START_REJECTED"); release();
            throw new IllegalStateException("MONITOR_START_REJECTED; state/approval must be reviewed, no automatic retry");
        }
    }
    private void tick() {
        if (!trial.beginCycle()) return;
        String error = null;
        try { coordinator.observeOnce(trial.settings().cycle()); error = coordinator.lastError(); }
        catch (RuntimeException failure) { error = "MONITOR_CYCLE_FAILED"; }
        finally {
            trial.finishCycle(error);
            if (trial.snapshot().stopReason() != null) halt(trial.snapshot().stopReason());
        }
    }
    private synchronized void halt(String reason) {
        trial.stop(reason); trial.unregistered();
        if (recurring != null) recurring.cancel(false);
        if (endTask != null) endTask.cancel(false);
        if (controlTask != null) controlTask.cancel(false);
        if (executor != null) executor.shutdown();
    }
    private void release() {
        try { if (processLock != null) processLock.release(); } catch (java.io.IOException ignored) { }
        try { if (processChannel != null) processChannel.close(); } catch (java.io.IOException ignored) { }
    }
    @jakarta.annotation.PreDestroy
    public void close() {
        halt("PROCESS_STOPPED");
        if (executor != null) {
            executor.shutdownNow();
            try { executor.awaitTermination(10, TimeUnit.SECONDS); }
            catch (InterruptedException error) { Thread.currentThread().interrupt(); }
            // Keep the OS lock until JVM exit if in-flight work has not terminated.
            if (executor.isTerminated()) release();
        } else release();
    }
}
