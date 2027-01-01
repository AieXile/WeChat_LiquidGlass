package io.github.liuran001.mmliquidglass;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.widget.Toast;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

// Only module-defined stages, geometry, class/field identifiers and switches.
// Never pass views, user text, conversation identifiers or exception messages.
final class HostDiagnostics {
    static final String OPTION = "LiquidGlass 适配诊断";
    private static final Executor WORKER = Executors.newSingleThreadExecutor();
    private static final Map<String, String> last = new HashMap<>();
    private static final String CACHE = "liquidglass_diagnostics_v2";
    private static final String SESSION = UUID.randomUUID().toString().substring(0, 8);
    private static WeakReference<Context> application = new WeakReference<>(null);
    private static String earlyError;
    private static int sequence;
    private static volatile long nextRetry = Long.MAX_VALUE;
    // Access only from WORKER.
    private static String build;
    private static DiagnosticJournal journal;
    static volatile int hooks, candidates = -1;
    static volatile String framework = "未知";
    static volatile int menuHooks;
    static volatile boolean footerHook, attachHook;

    // A disabled probe may recognize once and detach. Keep only in-process genuine
    // selector bits, then retry delivery separately from the potentially long journal.
    // No stored historical values, host preferences or scope can set a bit.
    private static final java.util.concurrent.ScheduledExecutorService CAPABILITY_WORKER=
            Executors.newSingleThreadScheduledExecutor();
    private static int capabilityMask,capabilityRetries;
    private static boolean capabilityBusy, reconnectPending;
    private static long capabilityNext, capabilityLastAttempt;
    private static String capabilityHostBuild;
    private static volatile String capabilityStatus=CapabilityGate.Report.NONE.name();
    static volatile String appearanceStatus="NONE";

    static synchronized void observeCapability(View view,int feature){
        if(view==null||feature<0||feature>CapabilityStore.CHAT)return;
        Context app=view.getContext().getApplicationContext();
        if(app==null)return;
        int updated=capabilityMask|(1<<feature);
        boolean changed=updated!=capabilityMask;
        capabilityMask=updated;
        if(changed)capabilityRetries=0;
        queueCapability(app,changed);
    }
    // A successful lifecycle hook sends a zero-mask hello if no real control matched.
    // A hello is never treated as a feature observation. A later resume resends actual
    // previously detected bits even if the probe stopped after its first successful match.
    static synchronized void resumeCapabilities(Context context){
        Context app=context.getApplicationContext();
        if(app==null)return;
        capabilityRetries=0;
        queueCapability(app,SystemClock.elapsedRealtime()-capabilityLastAttempt>=2000);
    }
    static synchronized void onBridgeConnected(Context app) {
        capabilityRetries = 0;
        if (capabilityBusy) reconnectPending = true;
        else queueCapability(app, true);
        WORKER.execute(() -> store(app, null, null));
    }

    private static synchronized void queueCapability(Context app,boolean force){
        if(!AppearanceProtocol.host(app.getPackageName())||capabilityBusy)return;
        if(!force&&SystemClock.elapsedRealtime()<capabilityNext)return;
        capabilityBusy=true;
        capabilityLastAttempt=SystemClock.elapsedRealtime();
        final int sent=capabilityMask;
        CAPABILITY_WORKER.execute(()->sendCapability(app,sent));
    }
    private static void sendCapability(Context app,int sent){
        CapabilityGate.Report status=CapabilityGate.Report.UNAVAILABLE;
        try{
            // Captured once in this injected process, independent of framework APK aliases.
            if(capabilityHostBuild==null||capabilityHostBuild.isEmpty())
                capabilityHostBuild=CapabilityStore.hostIdentity(app,app.getPackageName());
            if(capabilityHostBuild.isEmpty())status=CapabilityGate.Report.HOST_MISMATCH;
            else {
                Bundle data=new Bundle();
                data.putInt("mask",sent);
                data.putString("host",capabilityHostBuild);
                data.putString("generation",CapabilityStore.generation());
                Bundle ack=HostBridge.call(app,CapabilityStore.OBSERVE,null,data);
                if(ack!=null){
                    status=CapabilityGate.parseReport(ack.getString("status"));
                    if(status==CapabilityGate.Report.NONE||
                            (CapabilityGate.accepts(status)!=ack.getBoolean("stored")))status=CapabilityGate.Report.UNAVAILABLE;
                }
            }
        }catch(RuntimeException|LinkageError ignored){}
        if(!status.name().equals(capabilityStatus)){
            capabilityStatus=status.name();
            // Fixed enum and feature bitmask only, never a path, view or message.
            android.util.Log.i("LiquidGlass","capability bridge="+status+" mask="+sent);
        }
        synchronized(HostDiagnostics.class){
            capabilityBusy=false;
            boolean ok=CapabilityGate.accepts(status);
            // Keep repeated layout callbacks cheap; resuming after a transient denial
            // or module installation can retry within two seconds.
            capabilityNext=SystemClock.elapsedRealtime()+(ok?60000:2000);
            if (reconnectPending || sent != capabilityMask) {
                reconnectPending = false;
                capabilityRetries = 0;
                queueCapability(app, true);
            }
            else if(!ok&&status!=CapabilityGate.Report.MODULE_MISMATCH
                    &&status!=CapabilityGate.Report.LEGACY&&capabilityRetries<2){
                capabilityRetries++;
                long delay=capabilityRetries==1?2200:8000;
                CAPABILITY_WORKER.schedule(()->queueCapability(app,false),delay,
                        java.util.concurrent.TimeUnit.MILLISECONDS);
            }
        }
    }
    private static synchronized String capabilityReport(){
        return "Capability bridge: "+capabilityStatus+" | observed mask="+capabilityMask
                +" | appearance bridge: "+appearanceStatus;
    }

    private HostDiagnostics() {}

    static String type(String id, Class<?> expected, Object actual) {
        if (expected.isInstance(actual)) return "";
        return " " + id + " 预期=" + expected.getSimpleName()
                + " 实际=" + (actual == null ? "缺失" : actual.getClass().getName());
    }

    static void record(View view, DiagnosticEvent event) { record(view, event, ""); }

    static synchronized void record(View view, DiagnosticEvent event, String detail) {
        try {
            if (application.get() == null && view != null) {
                application = new WeakReference<>(view.getContext().getApplicationContext());
            }
            Context app = application.get();
            if (app == null) return;
            if (earlyError != null) {
                String error = earlyError;
                earlyError = null;
                record(null, DiagnosticEvent.EXCEPTION, error);
            }
            if (event == DiagnosticEvent.RESUME) {
                detail = framework + " 模块=" + BuildConfig.VERSION_NAME + "/" + BuildConfig.VERSION_CODE
                        + (LiquidGlassModule.app() == HostApp.QQ ? " " + QQChatMode.status()
                        : " 输入触摸Hook=" + footerHook + " 输入挂载Hook=" + attachHook + " 菜单Hook=" + menuHooks);
            }
            int theme = app.getResources().getConfiguration().uiMode & 48;
            String signature = event.name() + detail + "/" + theme + "/" + GlassConfig.tabColor
                    + "/" + GlassConfig.floatingTabs + "/" + GlassConfig.floatingChat;
            if (!signature.equals(last.get(event.area))) {
                Bundle data = new Bundle();
                data.putInt("hooks", hooks);
                data.putInt("matches", candidates);
                if (view != null) {
                    data.putInt("width", view.getWidth());
                    data.putInt("height", view.getHeight());
                    if (event == DiagnosticEvent.ATTACHED && LiquidGlassModule.app() != null) {
                        data.putBoolean("exact", LiquidGlassModule.app().isTabViewClass(view.getClass().getName()));
                    }
                }
                data.putInt("theme", theme);
                data.putInt("tint", GlassConfig.tabColor);
                data.putBoolean("tabs", GlassConfig.floatingTabs);
                data.putBoolean("chat", GlassConfig.floatingChat);
                data.putString("sequence", SESSION + "#" + ++sequence);
                data.putString("detail", detail);
                data.putString("time", Diagnostics.now());
                last.put(event.area, signature);
                WORKER.execute(() -> store(app, event, data));
            } else if (SystemClock.elapsedRealtime() >= nextRetry) {
                nextRetry = Long.MAX_VALUE;
                WORKER.execute(() -> store(app, null, null));
            }
        } catch (RuntimeException | LinkageError ignored) { }
    }

    static synchronized void error(String stage, Throwable cause) {
        try {
            String summary = stage + " " + DiagnosticEvent.error(cause);
            if (application.get() == null) earlyError = summary;
            else record(null, DiagnosticEvent.EXCEPTION, summary);
        } catch (RuntimeException | LinkageError ignored) { }
    }

    private static SharedPreferences local(Context app) {
        return app.getSharedPreferences(CACHE, Context.MODE_PRIVATE);
    }

    private static void load(Context app) {
        if (journal != null) return;
        build = Diagnostics.build(app, app.getPackageName());
        SharedPreferences prefs = local(app);
        if (build.isEmpty() || !build.equals(prefs.getString("build", null))) {
            prefs.edit().clear().apply();
        }
        journal = new DiagnosticJournal(prefs.getString("history", ""),
                prefs.getInt("pending", 0), prefs.getInt("dropped", 0));
    }

    private static void store(Context app, DiagnosticEvent event, Bundle data) {
        try {
            load(app);
            if (event != null) {
                String line = Diagnostics.line(event, data);
                journal.add(event, Diagnostics.state(data), line);
                SharedPreferences.Editor editor = local(app).edit();
                if (event.tree()) editor.putString(event.area, line);
                editor.putString("build", build).putString("history", journal.history())
                        .putInt("pending", journal.pending()).putInt("dropped", journal.dropped()).apply();
            }
            if (event == null || nextRetry == Long.MAX_VALUE || SystemClock.elapsedRealtime() >= nextRetry) {
                drain(app);
            }
        } catch (RuntimeException | LinkageError ignored) { }
    }

    private static void drain(Context app) {
        int before = journal.pending();
        if (before == 0) return;
        Bundle metadata = new Bundle();
        metadata.putString("build", build);
        journal.drain(row -> {
            try {
                Bundle ack = HostBridge.call(app, "record", row, metadata);
                return ack != null && ack.getBoolean("stored");
            } catch (RuntimeException denied) {
                return false;
            }
        });
        if (before != journal.pending()) local(app).edit().putInt("pending", journal.pending()).apply();
        nextRetry = journal.pending() == 0 ? Long.MAX_VALUE : SystemClock.elapsedRealtime() + 10000;
    }

    private static synchronized void clear(Context app) {
        last.clear();
        earlyError = null;
        WORKER.execute(() -> {
            journal = null;
            nextRetry = Long.MAX_VALUE;
            local(app).edit().clear().apply();
        });
    }

    private static String report(Context app) {
        try {
            load(app);
            drain(app);
            android.content.pm.PackageInfo info = app.getPackageManager().getPackageInfo(app.getPackageName(), 0);
            String header = Diagnostics.environment(app) + "\n" + framework + "\n" + capabilityReport() + "\n" + Diagnostics.describe(info);
            if (!build.equals(Diagnostics.build(info))) return header + "\n构建已变更，请重新进入应用后复现。";
            String sync = journal.pending() == 0 ? "无待回传事件" : "待回传 " + journal.pending();
            if (journal.dropped() > 0) sync += " · 超出上限未回传 " + journal.dropped();
            return header + "\n" + sync + "\n" + journal.report() + Diagnostics.trees(local(app).getAll(), "");
        } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException | LinkageError e) {
            return "读取诊断失败 " + DiagnosticEvent.error(e);
        }
    }

    static void show(View view) {
        Context context = view.getContext();
        Context app = context.getApplicationContext();
        try {
            GlassDialog dialog = new GlassDialog(context, GlassDialog.night(context), OPTION);
            android.widget.TextView contents = dialog.label("正在收集构建信息…", 13, dialog.ink);
            contents.setTextIsSelectable(true);
            dialog.panel.addView(contents);
            dialog.button("清空", false, () -> clear(app));
            dialog.button("关闭", false, null);
            View copy = dialog.button("复制", true, () -> {
                context.getSystemService(ClipboardManager.class).setPrimaryClip(
                        ClipData.newPlainText("LiquidGlass", contents.getText()));
                Toast.makeText(context, "已复制适配诊断", Toast.LENGTH_SHORT).show();
            });
            copy.setEnabled(false);
            dialog.show();
            WORKER.execute(() -> {
                String text = report(app);
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                    if (!dialog.isShowing()) return;
                    contents.setText(text);
                    copy.setEnabled(true);
                });
            });
        } catch (RuntimeException e) { LiquidGlassModule.logErr("diagnostic dialog", e); }
    }
}
