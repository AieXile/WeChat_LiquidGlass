package io.github.liuran001.mmliquidglass;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

final class HostSettings {
    private static final String WX_PAGE = "com.tencent.mm.plugin.setting.ui.setting_new.CommonSettingsUI";
    private static final String QQ_PAGE = "com.tencent.mobileqq.activity.QPublicFragmentActivity";
    private static final String QQ_FRAGMENT = "com.tencent.mobileqq.fragment.BottomTabSetting.NewBottomTabSettingFragment";
    static final String TABS = "首页悬浮底栏";
    static final String COLOR = "底栏图标和文字颜色";
    static final String CHAT = "聊天悬浮输入栏";
    static final String TITLE_CAPSULE = "聊天顶栏名称胶囊";

    static String colorLabel() {
        return LiquidGlassModule.app() == HostApp.QQ ? "底栏和发送键颜色" : COLOR;
    }

    static boolean colorEnabled() {
        return GlassConfig.floatingTabs || (LiquidGlassModule.app() == HostApp.QQ && GlassConfig.floatingChat);
    }

    private HostSettings() {}

    static void onResume(Activity activity, HostApp app) {
        String page = activity.getClass().getName();
        if (app == HostApp.WECHAT) {
            if (!WX_PAGE.equals(page)) return;
        } else if (!QQ_PAGE.equals(page)
                || !QQ_FRAGMENT.equals(activity.getIntent().getStringExtra("public_fragment_class"))) {
            return;
        }
        View root = activity.getWindow().getDecorView();
        root.post(() -> attach(activity, root, app, 0));
    }

    private static void attach(Activity activity, View root, HostApp app, int attempt) {
        if (activity.isFinishing() || activity.isDestroyed() || !root.isAttachedToWindow()) return;
        View list = null;
        try {
            boolean wx = app == HostApp.WECHAT;
            list = find(root, wx ? "com.tencent.mm.view.recyclerview.WxRecyclerView"
                    : "com.tencent.mobileqq.setting.widget.SettingOverScrollRecyclerView");
            if (list instanceof ViewGroup && ((ViewGroup) list).getChildCount() > 0) {
                if (wx) {
                    View toolbar = find(root, "androidx.appcompat.widget.Toolbar");
                    TextView title = toolbar == null ? null : toolbar.findViewById(android.R.id.text1);
                    if (title != null && title.length() > 0) {
                        WeChatSettings.bind((ViewGroup) list, title.getText().toString());
                        return;
                    }
                } else if (QQSettings.bind((ViewGroup) list)) {
                    return;
                }
            }
            if (attempt < 5) root.postDelayed(() -> attach(activity, root, app, attempt + 1), 140);
            else {
                ViewTrace.capture(list == null ? root : list, DiagnosticEvent.SETTINGS_TREE);
                HostDiagnostics.record(root, DiagnosticEvent.SETTINGS_ERROR, list == null
                        ? "未找到设置列表" : wx ? "未匹配到设置标题" : "未匹配到唯一频道开关或适配器");
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            ViewTrace.capture(list == null ? root : list, DiagnosticEvent.SETTINGS_TREE);
            LiquidGlassModule.logErr("native settings unavailable: " + app, e);
            HostDiagnostics.record(root, DiagnosticEvent.SETTINGS_ERROR, DiagnosticEvent.error(e));
        }
    }

    static View find(View root, String name) {
        if (name.equals(root.getClass().getName())) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View match = find(group.getChildAt(i), name);
                if (match != null) return match;
            }
        }
        return null;
    }

    static void change(String key, boolean value) {
        GlassConfig.save(key, value);
        HostDiagnostics.record(null, DiagnosticEvent.OPTIONS, key + "=" + value);
        if (GlassConfig.FLOATING_CHAT.equals(key)) {
            if (LiquidGlassModule.app() == HostApp.QQ) QQChat.refresh(value);
            else WeChatComposer.refreshWindows(value);
        }
        LiquidGlassModule.log(4, "native settings " + key + "=" + value);
    }
}
