package io.github.liuran001.mmliquidglass;

import android.annotation.TargetApi;
import android.app.Activity;
import android.app.Application;
import android.app.Instrumentation;
import android.content.SharedPreferences;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;
import java.lang.reflect.Executable;

/* JADX INFO: loaded from: classes.dex */
public class LiquidGlassModule extends XposedModule {
    static final String TAG = "LiquidGlass";
    private static volatile HostApp sApp;
    private static volatile int sResumeHits;
    private static boolean chatGapLogged;
    private static volatile LiquidGlassModule sSelf;
    private SharedPreferences appearance;
    private final HostLifetime lifetime = new HostLifetime();
    private static volatile boolean retired;
    private final SharedPreferences.OnSharedPreferenceChangeListener appearanceListener = new LiquidGlassModule$$ExternalSyntheticLambda0();

    interface AfterCallback {
        void after(XposedInterface.Chain chain) throws Throwable;
    }

    interface BeforeCallback {
        void before(XposedInterface.Chain chain) throws Throwable;
    }

    public LiquidGlassModule() {
        sSelf = this;
    }

    static HostApp app() {
        return sApp;
    }

    static void hookConversationTouch(java.lang.reflect.Method dispatch) {
        sSelf.hook(dispatch).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept(ConversationSwipe::dispatch);
    }

    static void hookChatPadding(java.lang.reflect.Method getter, int side) {
        sSelf.hook(getter).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).intercept(chain -> {
            Object value = chain.proceed();
            int inset = ChatViewport.extra(chain.getThisObject(), side);
            if (inset == 0) return value;
            return (Integer) value + inset;
        });
    }

    // ChattingScrollLayout computes and caches the list translation during both
    // layout and computeScroll. Correct its input so it owns the whole animation.
    static void hookChatBottomSpace(java.lang.reflect.Method getter) {
        sSelf.hook(getter).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).intercept(chain -> {
            Object value = chain.proceed();
            int extra = ChatViewport.extra(chain.getThisObject(), 1);
            if (extra == 0) return value;
            if (!chatGapLogged && (Integer) value > 0) {
                chatGapLogged = true;
                log(Log.INFO, "Chat viewport bottom space corrected");
            }
            return ChatViewportGeometry.bottomSpace((Integer) value, extra);
        });
    }

    static void hookChatAnchor(java.lang.reflect.Method selection) {
        sSelf.hook(selection).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).intercept(chain -> {
            int requested = (Integer) chain.getArg(1);
            int offset = ChatViewport.anchorOffset((android.view.ViewGroup) chain.getThisObject(), requested);
            if (offset == requested) return chain.proceed();
            return chain.proceed(new Object[]{chain.getArg(0), offset});
        });
    }

    static void hookAfter(Executable executable, AfterCallback afterCallback) {
        LiquidGlassModule liquidGlassModule = sSelf;
        if (liquidGlassModule == null) {
            throw new IllegalStateException("module instance not attached yet");
        }
        liquidGlassModule.hook(executable).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).intercept(new LiquidGlassModule$$ExternalSyntheticLambda1(afterCallback));
    }

    static void hookBefore(Executable executable, BeforeCallback beforeCallback) {
        LiquidGlassModule liquidGlassModule = sSelf;
        if (liquidGlassModule == null) {
            throw new IllegalStateException("module instance not attached yet");
        }
        liquidGlassModule.hook(executable).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).intercept(chain -> {
            if (retired) return chain.proceed();
            try {
                beforeCallback.before(chain);
            } catch (Throwable th) {
                logErr("before-hook failed", th);
            }
            return chain.proceed();
        });
    }

    static /* synthetic */ Object lambda$hookAfter$1(AfterCallback afterCallback, XposedInterface.Chain chain) throws Throwable {
        Object objProceed = chain.proceed();
        if (retired) return objProceed;
        try {
            afterCallback.after(chain);
        } catch (Throwable th) {
            logErr("after-hook failed", th);
        }
        return objProceed;
    }

    public void onModuleLoaded(XposedModuleInterface.ModuleLoadedParam moduleLoadedParam) {
        String processName = moduleLoadedParam.getProcessName();
        log(4, "onModuleLoaded process=" + processName + " api=" + getApiVersion() + " framework=" + getFrameworkName() + " " + getFrameworkVersion());
        HostApp hostAppForProcess = HostApp.forProcess(processName);
        if (hostAppForProcess == null) {
            log(4, "not a main process we dress up, detach");
            detach();
            return;
        }
        sApp = hostAppForProcess;
        HostDiagnostics.framework = getFrameworkName() + " " + getFrameworkVersion() + " API " + getApiVersion();
        loadAppearance();
        if (!(moduleLoadedParam instanceof HotReloadedParam)) {
            try {
                hookBefore(Instrumentation.class.getMethod("callApplicationOnCreate", Application.class),
                        chain -> {
                            Application app = (Application) chain.getArg(0);
                            if (!hostAppForProcess.pkg.equals(app.getPackageName())) return;
                            // A direct QQ launch can build the AIO before the first activity resumes.
                            if (hostAppForProcess == HostApp.QQ) GlassConfig.load(app);
                            lifetime.attach(app);
                        });
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                logErr("application lifecycle unavailable", e);
            }
        }
        try {
            hook(Instrumentation.class.getMethod("callActivityOnResume", Activity.class)).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).intercept(new LiquidGlassModule$$ExternalSyntheticLambda2(hostAppForProcess));
            log(4, "hooked Instrumentation.callActivityOnResume for " + String.valueOf(hostAppForProcess) + " (" + hostAppForProcess.launcherActivity + ")");
        } catch (Throwable th) {
            logErr("install resume hook failed", th);
        }
    }

    static /* synthetic */ Object lambda$onModuleLoaded$2(HostApp hostApp, XposedInterface.Chain chain) throws Throwable {
        if (retired) return chain.proceed();
        if (hostApp == HostApp.QQ && chain.getArg(0) instanceof Activity) {
            GlassConfig.load((Activity) chain.getArg(0));
        }
        Object objProceed = chain.proceed();
        if (retired) return objProceed;
        try {
            Object arg = chain.getArg(0);
            if (arg instanceof Activity) {
                Activity activity = (Activity) arg;
                String name = arg.getClass().getName();
                GlassConfig.load(activity);
                GlassConfig.onResume(activity);
                HostDiagnostics.resumeCapabilities(activity);
                HostDiagnostics.record(activity.getWindow().getDecorView(), DiagnosticEvent.RESUME);
                try {
                    HostSettings.onResume(activity, hostApp);
                } catch (RuntimeException e) {
                    logErr("settings page unavailable", e);
                }
                if (hostApp == HostApp.WECHAT) {
                    WeChatComposer.watch(activity.getWindow().getDecorView());
                } else if (hostApp == HostApp.QQ && (hostApp.launcherActivity.equals(name)
                        || "com.tencent.mobileqq.activity.ChatActivity".equals(name))) {
                    QQChat.watch(activity.getWindow().getDecorView());
                }
                if (hostApp.launcherActivity.equals(name)) {
                    sResumeHits++;
                    if (sResumeHits <= 3 || sResumeHits % 20 == 0) {
                        log(4, "home activity onResume #" + sResumeHits);
                    }
                    LiquidGlassInstaller.scheduleInstall(activity);
                }
            }
        } catch (Throwable th) {
            logErr("resume hook error", th);
        }
        return objProceed;
    }

    private void loadAppearance() {
        if (this.appearance != null) {
            return;
        }
        try {
            SharedPreferences remotePreferences = getRemotePreferences(GlassConfig.MODULE_PREFS);
            this.appearance = remotePreferences;
            remotePreferences.registerOnSharedPreferenceChangeListener(this.appearanceListener);
            updateAppearance(this.appearance);
        } catch (RuntimeException e) {
            logErr("remote appearance unavailable", e);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void updateAppearance(SharedPreferences sharedPreferences) {
        if (retired) return;
        int previous = GlassConfig.tabColor;
        GlassConfig.setDefaultBlack(sharedPreferences.getBoolean(GlassConfig.BLACK_TABS, false));
        if (GlassConfig.tabColor != previous) {
            LiquidGlassInstaller.invalidateAppearance();
        }
    }

    // libxposed dispatches onPackageLoaded on API 29 and newer.
    @Override
    @TargetApi(29)
    public void onPackageLoaded(XposedModuleInterface.PackageLoadedParam packageLoadedParam) {
        HostApp hostAppForPackage = HostApp.forPackage(packageLoadedParam.getPackageName());
        if (hostAppForPackage == null || !packageLoadedParam.isFirstPackage()) {
            return;
        }
        sApp = hostAppForPackage;
        log(4, "target package loaded: " + String.valueOf(hostAppForPackage) + " classLoader=" + String.valueOf(packageLoadedParam.getDefaultClassLoader()));
        installPackage(hostAppForPackage, packageLoadedParam.getDefaultClassLoader());
    }

    private void installPackage(HostApp hostAppForPackage, ClassLoader loader) {
        TabBarBridge.install(hostAppForPackage, loader);
        if (hostAppForPackage == HostApp.WECHAT) {
            WeChatComposer.installTouchHook();
            WeChatComposer.installFooterProbe(loader);
            WeChatMenus.install();
        } else if (hostAppForPackage == HostApp.QQ) {
            QQChatMode.install(this, loader);
        }
    }

    @Override public boolean onHotReloading(HotReloadingParam param) {
        Application app = lifetime.idleApplication();
        if (app == null || sApp == null || param.getExtras() == null
                || !sApp.pkg.equals(param.getExtras().getString("host"))) return false;
        // The application belongs to the host loader. Never transfer a module
        // view, hook callback, settings object or cached capability mask.
        param.setSavedInstanceState(new java.lang.ref.WeakReference<>(app));
        if (!lifetime.retire(app)) return false;
        retired = true;
        if (appearance != null) appearance.unregisterOnSharedPreferenceChangeListener(appearanceListener);
        return true;
    }

    @Override public void onHotReloaded(HotReloadedParam param) {
        HostApp host = HostApp.forProcess(param.getProcessName());
        if (host == null || !(param.getSavedInstanceState() instanceof java.lang.ref.WeakReference<?> ref)
                || !(ref.get() instanceof Application app) || !host.pkg.equals(app.getPackageName()))
            throw new IllegalStateException("Missing host application");
        for (XposedInterface.HookHandle handle : param.getOldHookHandles()) handle.unhook();
        // libxposed does not replay package/application callbacks on hot reload.
        onModuleLoaded(param);
        lifetime.attach(app);
        installPackage(host, app.getClassLoader());
        GlassConfig.load(app);
        HostBridge.listen(app);
        HostDiagnostics.resumeCapabilities(app);
    }

    static void log(int i, String str) {
        Log.println(i, TAG, str);
    }

    static void logErr(String str, Throwable th) {
        HostDiagnostics.error(str, th);
        Log.e(TAG, str, th);
    }
}
