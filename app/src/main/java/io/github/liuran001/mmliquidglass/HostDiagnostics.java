package io.github.liuran001.mmliquidglass;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import java.util.HashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

// Host side. Never send a view, hierarchy, exception message or editable content across processes.
final class HostDiagnostics {
    private static final Executor WORKER = Executors.newSingleThreadExecutor();
    private static final HashMap<String, DiagnosticEvent> last = new HashMap<>();
    private static int lastColor;
    private static boolean lastTabs, lastChat;
    private static final Uri URI = Uri.parse("content://" + BuildConfig.APPLICATION_ID + ".diagnostics");
    static volatile int hooks, candidates = -1;

    private HostDiagnostics() {}

    static synchronized void record(View view, DiagnosticEvent event) {
        if (lastColor != GlassConfig.tabColor || lastTabs != GlassConfig.floatingTabs
                || lastChat != GlassConfig.floatingChat) {
            last.clear();
            lastColor = GlassConfig.tabColor;
            lastTabs = GlassConfig.floatingTabs;
            lastChat = GlassConfig.floatingChat;
        }
        if (last.get(event.area) == event) return;
        try {
            Context app = view.getContext().getApplicationContext();
            if (app == null) return;
            Bundle data = new Bundle();
            data.putInt("hooks", hooks);
            data.putInt("matches", candidates);
            if (event == DiagnosticEvent.ATTACHED && app.getPackageName() != null) {
                HostApp host = HostApp.forPackage(app.getPackageName());
                data.putBoolean("exact", host != null && host.isTabViewClass(view.getClass().getName()));
            }
            data.putInt("width", view.getWidth());
            data.putInt("height", view.getHeight());
            data.putInt("theme", view.getResources().getConfiguration().uiMode & 48);
            data.putInt("tint", GlassConfig.tabColor);
            data.putBoolean("tabs", GlassConfig.floatingTabs);
            data.putBoolean("chat", GlassConfig.floatingChat);
            last.put(event.area, event);
            WORKER.execute(() -> {
                try {
                    app.getContentResolver().call(URI, event.name(), null, data);
                } catch (RuntimeException unavailable) {
                    LiquidGlassModule.log(5, "local diagnostics unavailable: " + event.name());
                }
            });
        } catch (RuntimeException ignored) {
            // A diagnostic failure must never affect the host.
        }
    }
}
