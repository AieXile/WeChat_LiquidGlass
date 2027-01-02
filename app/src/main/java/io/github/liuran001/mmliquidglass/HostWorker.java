package io.github.liuran001.mmliquidglass;

import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Host-only serial queues. Never interrupt an in-flight preference commit or Binder call. */
final class HostWorker {
    static final HostWorker SETTINGS = new HostWorker();
    static final HostWorker DIAGNOSTICS = new HostWorker();
    static final HostWorker REPORT = new HostWorker();
    private static boolean retired;
    private final ScheduledThreadPoolExecutor pool = new ScheduledThreadPoolExecutor(1);

    private HostWorker() {
        // Idle threads must not pin the old module loader after a reload.
        pool.setKeepAliveTime(500, TimeUnit.MILLISECONDS);
        pool.allowCoreThreadTimeOut(true);
    }

    void execute(Runnable task) { schedule(task, 0, TimeUnit.MILLISECONDS); }

    void schedule(Runnable task, long delay, TimeUnit unit) {
        synchronized (HostWorker.class) {
            if (!retired) pool.schedule(task, delay, unit);
        }
    }

    private boolean idle() {
        return pool.getPoolSize() == 0 && pool.getQueue().isEmpty();
    }

    static synchronized boolean retireIfIdle() {
        if (retired || !SETTINGS.idle() || !DIAGNOSTICS.idle() || !REPORT.idle()) return false;
        retired = true;
        SETTINGS.pool.shutdown();
        DIAGNOSTICS.pool.shutdown();
        REPORT.pool.shutdown();
        return true;
    }
}
