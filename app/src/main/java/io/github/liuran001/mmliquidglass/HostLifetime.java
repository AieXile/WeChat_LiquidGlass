package io.github.liuran001.mmliquidglass;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import java.util.WeakHashMap;

/** One generation of the injected module. Never swap code under a retained view tree. */
final class HostLifetime implements Application.ActivityLifecycleCallbacks {
    private final WeakHashMap<Activity, Boolean> screens = new WeakHashMap<>();
    private Application application;
    private boolean retiring;

    synchronized void attach(Application app) {
        if (application != null || retiring) return;
        app.registerActivityLifecycleCallbacks(this);
        application = app;
    }

    synchronized Application idleApplication() {
        return !retiring && screens.isEmpty() ? application : null;
    }

    synchronized boolean retire(Application app) {
        if (app != idleApplication() || app == null || !HostWorker.retireIfIdle()) return false;
        retiring = true;
        app.unregisterActivityLifecycleCallbacks(this);
        HostBridge.stopListening(app);
        GlassConfig.cancelCallbacks();
        return true;
    }

    // Keep even a destroyed Activity as a weak key until its last external
    // owner releases it. Its decor may still contain tags, listeners or views.
    @Override public synchronized void onActivityPreCreated(Activity a, Bundle state) { screens.put(a, true); }
    @Override public synchronized void onActivityCreated(Activity a, Bundle state) { screens.put(a, true); }
    @Override public void onActivityStarted(Activity a) {}
    @Override public void onActivityResumed(Activity a) {}
    @Override public void onActivityPaused(Activity a) {}
    @Override public void onActivityStopped(Activity a) {}
    @Override public void onActivitySaveInstanceState(Activity a, Bundle state) {}
    @Override public void onActivityDestroyed(Activity a) {}
}
