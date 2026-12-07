package io.github.liuran001.mmliquidglass;

/* JADX INFO: loaded from: classes.dex */
final class HostApp {
    private static final HostApp[] ALL;
    static final HostApp QQ;
    static final HostApp WECHAT;
    final String currentIndexMethod;
    final String[] hiddenSiblings;
    final String[] iconClassSuffixes;
    final String launcherActivity;
    final String pkg;
    final boolean preferTextColorProbe;
    final String[] tabSwitchMethods;
    final String[] tabViewClasses;
    final String uiPrefix;

    static {
        HostApp hostApp = new HostApp("com.tencent.mm", "com.tencent.mm.ui.LauncherUI", new String[]{"com.tencent.mm.ui.LauncherUIBottomTabView"}, new String[]{"setTo"}, "getCurIdx", new String[0], new String[]{"TabIconView"}, false, "com.tencent.mm.ui.");
        WECHAT = hostApp;
        HostApp hostApp2 = new HostApp("com.tencent.mobileqq", "com.tencent.mobileqq.activity.SplashActivity", new String[]{"com.tencent.mobileqq.widget.QQTabWidget", "com.tencent.mobileqq.widget.QQTabLayout"}, new String[]{"setCurrentTab"}, "getCurrentTab", new String[]{"com.tencent.qui.quiblurview.QQBlurViewWrapper"}, new String[]{"TabDragAnimationView"}, true, "com.tencent.mobileqq.");
        QQ = hostApp2;
        ALL = new HostApp[]{hostApp, hostApp2};
    }

    private HostApp(String str, String str2, String[] strArr, String[] strArr2, String str3, String[] strArr3, String[] strArr4, boolean z, String str4) {
        this.pkg = str;
        this.launcherActivity = str2;
        this.tabViewClasses = strArr;
        this.tabSwitchMethods = strArr2;
        this.currentIndexMethod = str3;
        this.hiddenSiblings = strArr3;
        this.iconClassSuffixes = strArr4;
        this.preferTextColorProbe = z;
        this.uiPrefix = str4;
    }

    static HostApp forProcess(String str) {
        for (HostApp hostApp : ALL) {
            if (hostApp.pkg.equals(str)) {
                return hostApp;
            }
        }
        return null;
    }

    static HostApp forPackage(String str) {
        for (HostApp hostApp : ALL) {
            if (hostApp.pkg.equals(str)) {
                return hostApp;
            }
        }
        return null;
    }

    boolean isTabViewClass(String str) {
        for (String str2 : this.tabViewClasses) {
            if (str2.equals(str)) {
                return true;
            }
        }
        return false;
    }

    boolean isHiddenSibling(String str) {
        for (String str2 : this.hiddenSiblings) {
            if (str2.equals(str)) {
                return true;
            }
        }
        return false;
    }

    boolean isTabIconClass(String str) {
        for (String str2 : this.iconClassSuffixes) {
            if (str.endsWith(str2)) {
                return true;
            }
        }
        return false;
    }

    public String toString() {
        return this.pkg;
    }
}
