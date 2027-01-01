package io.github.liuran001.mmliquidglass;

import android.annotation.TargetApi;
import android.app.Activity;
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
        // A direct launch can build the AIO before the first activity resumes.
        if (hostAppForProcess == HostApp.QQ) {
            try {
                hookBefore(Instrumentation.class.getMethod("callApplicationOnCreate", android.app.Application.class),
                        chain -> {
                            android.app.Application qq = (android.app.Application) chain.getArg(0);
                            if (HostApp.QQ.pkg.equals(qq.getPackageName())) GlassConfig.load(qq);
                        });
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                logErr("QQ early config unavailable", e);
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
        if (hostApp == HostApp.QQ && chain.getArg(0) instanceof Activity) {
            GlassConfig.load((Activity) chain.getArg(0));
        }
        Object objProceed = chain.proceed();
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
        TabBarBridge.install(hostAppForPackage, packageLoadedParam.getDefaultClassLoader());
        if (hostAppForPackage == HostApp.WECHAT) {
            WeChatComposer.installTouchHook();
            WeChatComposer.installFooterProbe(packageLoadedParam.getDefaultClassLoader());
            WeChatMenus.install();
        } else if (hostAppForPackage == HostApp.QQ) {
            QQChatMode.install(this, packageLoadedParam.getDefaultClassLoader());
        }
    }

    static void log(int i, String str) {
        Log.println(i, TAG, str);
    }

    static void logErr(String str, Throwable th) {
        HostDiagnostics.error(str, th);
        Log.e(TAG, str, th);
    }
}
