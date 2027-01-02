package io.github.liuran001.mmliquidglass;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import java.lang.ref.WeakReference;

/** Existing host-local cache. The narrow module-side appearance bridge reconciles explicit edits. */
final class GlassConfig {
    static final float BAR_VERTICAL_INSET_DP = 2.0f;
    static final float BAR_WIDTH_FRACTION = 0.74f;
    static final String BLACK_TABS = "black_tabs";
    static final String FLOATING_TABS = "floating_tabs";
    static final String FLOATING_CHAT = "floating_chat";
    static final String TITLE_CAPSULE = AppearanceProtocol.TITLE_KEY;
    static final String HOME_BAR_OFFSET = AppearanceProtocol.OFFSET_KEY;
    static final String MODULE_PREFS = "appearance";
    private static final String PREFS = "wx_liquid_glass_cfg";
    static volatile int barOffsetDp = AppearanceProtocol.OFFSET_DEFAULT_DP;
    private static final String TAB_COLOR = "tab_color";
    static volatile int tabColor;
    static volatile boolean floatingTabs = true;
    static volatile boolean floatingChat = true;
    static volatile boolean titleCapsule;
    private static boolean defaultBlack;
    private static SharedPreferences local;
    private static Context bridgeContext;
    private static Handler main;
    private static final HostWorker SYNC_WORKER = HostWorker.SETTINGS;

    static synchronized void cancelCallbacks() {
        if (main != null) main.removeCallbacksAndMessages(null);
        main = null;
        bridgeContext = null;
    }
    private static final long[] revisions = new long[AppearanceProtocol.COUNT];
    private static final long[] generations = new long[AppearanceProtocol.COUNT];
    private static final boolean[] dirty = new boolean[AppearanceProtocol.COUNT];
    private static boolean syncBusy, syncAgain;
    private static WeakReference<Activity> resumed = new WeakReference<>(null);

    static synchronized boolean chatEnabled() { return local != null && floatingChat; }
    private GlassConfig() {}

    private static String revKey(int i) { return "_appearance_bridge_rev_" + AppearanceProtocol.KEYS[i]; }
    private static String dirtyKey(int i) { return "_appearance_bridge_dirty_" + AppearanceProtocol.KEYS[i]; }

    // Preserve the original local read path, including the legacy LSPosed color default.
    // Never make a ContentResolver request from this hot path.
    static synchronized void load(Context context) {
        if (local != null) return;
        try {
            local = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            Object cachedOffset=local.getAll().get("barOffsetDp");
            barOffsetDp=AppearanceProtocol.valid(AppearanceProtocol.OFFSET,cachedOffset)
                    ?(Integer)cachedOffset:AppearanceProtocol.OFFSET_DEFAULT_DP;
            floatingTabs = local.getBoolean(FLOATING_TABS, true);
            floatingChat = local.getBoolean(FLOATING_CHAT, true);
            titleCapsule = local.getBoolean(TITLE_CAPSULE, false);
            readColor();
        } catch (Throwable th) {
            local = null;
            LiquidGlassModule.logErr("config load failed", th);
            return;
        }
        // Optional synchronization must never invalidate the original usable local configuration.
        try {
            for(int i=0;i<AppearanceProtocol.COUNT;i++){
                Object r=local.getAll().get(revKey(i)), d=local.getAll().get(dirtyKey(i));
                revisions[i]=r instanceof Long ? Math.max(0,(Long)r) : 0;
                dirty[i]=Boolean.TRUE.equals(d);
            }
            Context app=context.getApplicationContext();
            bridgeContext=app==null?context:app;
            if(context.getMainLooper()!=null)main=new Handler(context.getMainLooper());
            requestSync();
        } catch (RuntimeException ignored) { bridgeContext=null; }
    }

    static synchronized void onResume(Activity activity) {
        if (local == null) return;
        resumed = new WeakReference<>(activity);
        if(main==null && activity.getMainLooper()!=null)main=new Handler(activity.getMainLooper());
        try {
            HostBridge.listen(activity.getApplicationContext());
        } catch (RuntimeException | LinkageError unavailable) {
            HostDiagnostics.error("HostBridge", unavailable);
        }
        requestSync();
    }

    static synchronized void setDefaultBlack(boolean value) {
        int previous = tabColor;
        defaultBlack = value;
        readColor();
        if (local != null && previous != tabColor) {
            generations[2]++;
            requestSync();
        }
    }

    private static void readColor() {
        boolean black = local == null ? defaultBlack : local.getBoolean(BLACK_TABS, defaultBlack);
        tabColor = local != null && local.contains(TAB_COLOR)
                ? TabTint.resolve(local.getInt(TAB_COLOR, 0), black)
                : black ? TabTint.BLACK : TabTint.ORIGINAL;
    }

    private static Object value(int i) {
        if(i==0)return floatingTabs;
        if(i==1)return floatingChat;
        if(i==AppearanceProtocol.TITLE)return titleCapsule;
        if(i==AppearanceProtocol.OFFSET)return barOffsetDp;
        return tabColor;
    }

    private static void markDirty(SharedPreferences.Editor edit,int i) {
        dirty[i]=true;generations[i]++;
        edit.putBoolean(dirtyKey(i),true);
    }

    static synchronized void saveColor(int color) {
        if (local == null || !AppearanceProtocol.valid(2,color)) return;
        SharedPreferences.Editor e=local.edit().putInt(TAB_COLOR,color);
        markDirty(e,2);e.apply();tabColor=color;
        requestSync();
    }

    static synchronized void save(String key, boolean value) {
        int i=AppearanceProtocol.index(key);
        if (local==null || !AppearanceProtocol.valid(i,value)) return;
        SharedPreferences.Editor e=local.edit().putBoolean(key,value);
        markDirty(e,i);e.apply();
        if (FLOATING_TABS.equals(key)) floatingTabs = value;
        if (FLOATING_CHAT.equals(key)) floatingChat = value;
        if (TITLE_CAPSULE.equals(key)) titleCapsule = value;
        requestSync();
    }

    static synchronized void requestSync() {
        if(local==null || bridgeContext==null || main==null || !AppearanceProtocol.host(bridgeContext.getPackageName()))return;
        if(syncBusy){syncAgain=true;return;}
        syncBusy=true;
        SYNC_WORKER.execute(GlassConfig::syncWorker);
    }

    private static void syncWorker() {
        final Context context;
        final long[] snapshotGenerations;
        final Bundle input=new Bundle();
        synchronized(GlassConfig.class){
            context=bridgeContext;
            snapshotGenerations=generations.clone();
            for(int i=0;i<AppearanceProtocol.COUNT;i++){
                AppearanceStore.putValue(input,i,value(i));
                input.putLong("r"+i,revisions[i]);
                // Until the user picks a color, keep tracking the legacy default across
                // process restarts. A newer explicit module edit still wins by revision.
                input.putBoolean("d"+i, dirty[i] || (i == 2 && !local.contains(TAB_COLOR)));
            }
        }
        try {
            Bundle result=HostBridge.call(context,AppearanceStore.SYNC,null,input);
            if(!validResult(result)){
                HostDiagnostics.appearanceStatus="UNAVAILABLE";
                return; // Keep host-local behavior when the provider is unreachable.
            }
            HostDiagnostics.appearanceStatus="RECEIVED";
            Bundle ack=new Bundle();
            boolean tabsChanged=false,chatChanged=false,colorChanged=false,offsetChanged=false;
            boolean committed;
            synchronized(GlassConfig.class){
                if(local==null)return;
                SharedPreferences.Editor edit=local.edit();
                for(int i=0;i<AppearanceProtocol.COUNT;i++){
                    long rev=result.getLong("r"+i);
                    Object wanted=result.get("v"+i);
                    if(snapshotGenerations[i]!=generations[i]){
                        // A newer native edit occurred while the request was in flight. Only advance its
                        // observed revision if this RPC accepted our older native edit, not a remote edit.
                        if(result.getBoolean("a"+i) && wanted.equals(input.get("v"+i))){
                            revisions[i]=rev;edit.putLong(revKey(i),rev);
                        }
                        syncAgain=true;
                        continue;
                    }
                    boolean changed=!wanted.equals(value(i));
                    if(i==0){ floatingTabs=(Boolean)wanted;edit.putBoolean(FLOATING_TABS,floatingTabs);tabsChanged=changed; }
                    else if(i==1){ floatingChat=(Boolean)wanted;edit.putBoolean(FLOATING_CHAT,floatingChat);chatChanged=changed; }
                    else if(i==AppearanceProtocol.TITLE){
                        titleCapsule=(Boolean)wanted;
                        edit.putBoolean(TITLE_CAPSULE,titleCapsule);
                        chatChanged |= changed && floatingChat;
                    }
                    else if(i==AppearanceProtocol.OFFSET){
                        barOffsetDp=(Integer)wanted;
                        edit.putInt("barOffsetDp",barOffsetDp);
                        offsetChanged=changed;
                    }
                    else if (changed) {
                        // A read-only sync must not pin the inherited LSPosed/black_tabs default.
                        tabColor = (Integer)wanted;
                        edit.putInt(TAB_COLOR, tabColor);
                        colorChanged = true;
                    }
                    revisions[i]=rev;dirty[i]=false;
                    edit.putLong(revKey(i),rev).putBoolean(dirtyKey(i),false);
                    AppearanceStore.putValue(ack,i,wanted);ack.putLong("r"+i,rev);
                }
                committed=edit.commit();
            }
            if(tabsChanged || chatChanged || colorChanged || offsetChanged){
                final boolean t=tabsChanged,h=chatChanged,c=colorChanged,b=offsetChanged;
                Handler dispatcher;
                synchronized(GlassConfig.class){dispatcher=main;}
                if(dispatcher!=null)dispatcher.post(() -> applyRuntime(t,h,c,b));
            }
            // Acknowledgement is strictly after values are loaded and local cache commit succeeds;
            // it does not claim that the hooked UI has rendered or changed.
            if(committed&&!ack.isEmpty()){
                Bundle resultAck=HostBridge.call(context,AppearanceStore.ACK,null,ack);
                HostDiagnostics.appearanceStatus=resultAck!=null&&resultAck.getBoolean("stored")?"SYNCED":"ACK_PENDING";
            }
        } catch(RuntimeException ignored) {
            HostDiagnostics.appearanceStatus="UNAVAILABLE";
            // A denied/unavailable provider must never disable the host's private settings.
        } finally {
            synchronized(GlassConfig.class){
                syncBusy=false;
                if(syncAgain){syncAgain=false;requestSync();}
            }
        }
    }

    private static boolean validResult(Bundle result){
        if(result==null||result.size()!=AppearanceProtocol.COUNT*3)return false;
        for(int i=0;i<AppearanceProtocol.COUNT;i++){
            if(!AppearanceProtocol.valid(i,result.get("v"+i))||!(result.get("r"+i) instanceof Long)
                    ||result.getLong("r"+i)<=0||!(result.get("a"+i) instanceof Boolean))return false;
        }
        return true;
    }

    private static void applyRuntime(boolean tabs,boolean chat,boolean color,boolean offset) {
        try {
            HostApp app=LiquidGlassModule.app();
            if(color)LiquidGlassInstaller.invalidateAppearance();
            if(offset&&floatingTabs)LiquidGlassInstaller.refreshBarOffset();
            if(chat){
                if(app==HostApp.QQ)QQChat.refresh(floatingChat);
                else if(app==HostApp.WECHAT)WeChatComposer.refreshWindows(floatingChat);
            }
            if(tabs){
                Activity active;
                synchronized(GlassConfig.class){active=resumed.get();}
                if(app!=null&&active!=null&&!active.isDestroyed()&&!active.isFinishing()
                        &&app.launcherActivity.equals(active.getClass().getName()))
                    LiquidGlassInstaller.scheduleInstall(active);
            }
        } catch(RuntimeException failure) {
            LiquidGlassModule.logErr("appearance refresh failed",failure);
        }
    }
}
