package io.github.liuran001.mmliquidglass;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import java.lang.ref.WeakReference;
import java.util.concurrent.Executors;
import java.util.concurrent.Executor;

public class SettingsActivity extends Activity {
    int BLUE = 0xff1666df, INK = 0xff102745, MUTED = 0xff546a84, BG = 0xfff2f7ff;
    private boolean dark;
    static final String PROJECT = "WeChat_LiquidGlass";
    static final String URL = "https://github.com/AieXile/" + PROJECT;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Executor IO = Executors.newSingleThreadExecutor();
    private static WeakReference<SettingsActivity> active = new WeakReference<>(null);
    private static XposedService service;
    private static boolean listening;
    private static String framework = "等待框架连接";
    private static String scope = "";
    LinearLayout body;
    TextView status, version, checkUpdate;
    private TextView release;
    private TextView launcherAction;
    private TextView failure, collect, viewReport;
    private final Runnable checkConnection = () -> {
        if (service == null) recordFrameworkFailure("打开模块 5 秒后仍未连接框架");
    };
    private final SharedPreferences.OnSharedPreferenceChangeListener reportsChanged =
            (prefs, key) -> {
                if (key == null || key.equals("manual") || key.endsWith("failure")
                        || key.equals("frameworkFailure") || key.endsWith("build")) updateReports();
            };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        dark = GlassDialog.night(this);
        if (dark) {
            BLUE = 0xff86bbff;
            INK = 0xffeff5ff;
            MUTED = 0xffb2c2d9;
            BG = 0xff0d1623;
        }
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        body = column();
        body.setPadding(dp(18), dp(12), dp(18), dp(28));
        scroll.addView(body);
        buildPage();
        setContentView(scroll);
        if (!listening) {
            listening = true;
            XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener() {
                @Override public void onServiceBind(XposedService bound) {
                    MAIN.post(() -> { service = bound; refresh(); });
                }
                @Override public void onServiceDied(XposedService lost) {
                    MAIN.post(() -> {
                        if (service != lost) return;
                        service = null;
                        framework = "框架未连接";
                        scope = "";
                        update();
                    });
                }
            });
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (launcherAction != null) updateLauncherAction();
        active = new WeakReference<>(this);
        updateRelease(null, false);
        if (release != null) ReleaseCheck.check(this, false);
        if (failure != null) {
            Diagnostics.prefs(this).registerOnSharedPreferenceChangeListener(reportsChanged);
            MAIN.postDelayed(checkConnection, 5000);
            updateReports();
        }
        update();
        refresh();
    }

    @Override protected void onPause() {
        if (active.get() == this) active.clear();
        MAIN.removeCallbacks(checkConnection);
        if (failure != null) Diagnostics.prefs(this).unregisterOnSharedPreferenceChangeListener(reportsChanged);
        super.onPause();
    }

    private static void refresh() {
        XposedService bound = service;
        if (bound == null) return;
        IO.execute(() -> {
            try {
                String name = bound.getFrameworkName() + " " + bound.getFrameworkVersion();
                String targets = "";
                try {
                    java.util.List<String> apps = bound.getScope();
                    boolean wx = apps.contains("com.tencent.mm"), qq = apps.contains("com.tencent.mobileqq");
                    targets = wx && qq ? "微信、QQ 已勾选" : wx ? "已勾选微信" : qq ? "已勾选 QQ" : "尚未勾选应用";
                } catch (RuntimeException ignored) {}
                String result = targets;
                MAIN.post(() -> {
                    if (service == bound) { framework = name; scope = result; update(); }
                });
            } catch (RuntimeException e) {
                MAIN.post(() -> {
                    if (service == bound) { framework = "暂时无法读取版本"; scope = ""; update(); }
                });
            }
        });
    }

    private static void update() {
        SettingsActivity page = active.get();
        if (page == null || page.isDestroyed()) return;
        if (page.status != null) page.status.setText(scope.isEmpty()
                ? framework : page.getString(R.string.framework_scope, framework, scope));
        if (page.version != null) page.version.setText(framework);
        if (page.failure != null && "尚未勾选应用".equals(scope))
            page.recordFrameworkFailure(framework + " · " + scope);
    }

    static void updateRelease(String error, boolean manual) {
        SettingsActivity page = active.get();
        if (page == null || page.isDestroyed() || page.isFinishing()) return;
        String tag = ReleaseCheck.available(page);
        if (page.release != null) {
            page.release.setVisibility(tag == null ? View.GONE : View.VISIBLE);
            if (tag != null) {
                String title = "发现新版本 " + tag + "   ·   查看发布页  ›";
                page.release.setText(title);
            }
        }
        if (page.checkUpdate == null) return;
        boolean waiting = ReleaseCheck.checking && ReleaseCheck.manualPending;
        page.checkUpdate.setText(waiting ? "正在检查…" : "检查更新");
        page.checkUpdate.setEnabled(!waiting);
        if (!manual || ReleaseCheck.checking) return;
        String title = error != null ? "检查更新失败" : tag == null ? "已是最新版本" : "发现新版本 " + tag;
        GlassDialog dialog = new GlassDialog(page, page.dark, title);
        String detail = error != null ? error : tag == null ? "当前版本与 GitHub 正式版一致或更新。"
                : "前往 GitHub 查看更新说明和安装包。";
        dialog.panel.addView(dialog.label(detail, 15, dialog.muted));
        dialog.button("关闭", false, null);
        dialog.button("打开 GitHub", true, page::openReleases);
        dialog.show();
    }

    private void openReleases() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(ReleaseCheck.PAGE)));
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, "未找到可用的浏览器", Toast.LENGTH_SHORT).show();
        }
    }

    void buildPage() {
        LinearLayout nav = horizontal();
        TextView brand = text("LiquidGlass", 19, INK, true);
        nav.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView about = action("关于项目  ›");
        about.setOnClickListener(v -> startActivity(new Intent(this, AboutActivity.class)));
        nav.addView(about);
        add(body, nav, 0);
        FrameLayout banner = new FrameLayout(this);
        GradientDrawable sky = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff1254d5, 0xff2478f5, 0xff55adff});
        sky.setCornerRadius(dp(24));
        banner.setBackground(sky);
        banner.setClipToOutline(true);
        banner.addView(new View(this) {
            final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
                float x=w-dp(37), y=dp(28), r=dp(69);
                paint.setShader(new LinearGradient(x-r,y-r,x+r,y+r,
                        new int[]{0x99ffffff,0x10bdeaff,0x665dbfff,0xbeefffff}, null, Shader.TileMode.CLAMP));
            }
            @Override protected void onDraw(Canvas c) {
                float x=getWidth()-dp(37), y=dp(28), r=dp(69);
                c.drawCircle(x,y,r,paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1));
                c.drawCircle(x,y,r-1,paint);
                paint.setStrokeWidth(dp(4));
                c.drawCircle(x,y,r-dp(11),paint);
                paint.setStyle(Paint.Style.FILL);
            }
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                setMeasuredDimension(MeasureSpec.getSize(widthSpec), MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
                        ? MeasureSpec.getSize(heightSpec) : 0);
            }
        }, -1, -1);
        LinearLayout copy = column();
        copy.setPadding(dp(21),dp(24),dp(18),dp(23));
        add(copy, text("底栏液态玻璃", 25, Color.WHITE, true), 0);
        status = text("", 13, Color.WHITE, false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(copy, status, 10);
        banner.addView(copy, -1, -2);
        add(body, banner, 10);
        release = action("");
        release.setGravity(Gravity.CENTER);
        release.setPadding(dp(14), dp(6), dp(14), dp(6));
        GradientDrawable notice = new GradientDrawable();
        notice.setColor(dark ? 0xff25364e : 0xffdeedff);
        notice.setCornerRadius(dp(20));
        release.setBackground(notice);
        release.setOnClickListener(v -> openReleases());
        release.setVisibility(View.GONE);
        add(body, release, 12);
        LinearLayout diagnostics = card();
        add(diagnostics, text("适配诊断", 18, INK, true), 0);
        failure = text("", 14, MUTED, false);
        add(diagnostics, failure, 6);
        add(diagnostics, text("请先复现问题。输入栏异常时，点一下输入框，打开并收起键盘，再收集信息。报告含控件结构和尺寸，不含聊天内容。若缺少记录，可从微信「设置 → 聊天」或 QQ「主页底部导航栏设置」复制适配诊断。", 13, MUTED, false), 4);
        LinearLayout actions = horizontal();
        collect = action("收集信息");
        viewReport = action("查看记录");
        collect.setGravity(Gravity.CENTER);
        collect.setTextColor(Color.WHITE);
        collect.setOnFocusChangeListener(null);
        GradientDrawable primary = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xff1254d5, 0xff2478f5});
        primary.setCornerRadius(dp(24));
        collect.setBackground(primary);
        viewReport.setGravity(Gravity.CENTER);
        GradientDrawable secondary = new GradientDrawable();
        secondary.setColor(dark ? 0xff25364e : 0xffedf4ff);
        secondary.setCornerRadius(dp(24));
        viewReport.setBackground(secondary);
        actions.addView(collect, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams other = new LinearLayout.LayoutParams(0, -2, 1);
        other.setMarginStart(dp(10));
        actions.addView(viewReport, other);
        add(diagnostics, actions, 14);
        collect.setOnClickListener(v -> collectReport());
        viewReport.setOnClickListener(v -> showReport());
        LinearLayout launcher = card();
        launcherAction = action("");
        add(launcher, launcherAction, 0);
        add(launcher, text("隐藏后可从 LSPosed 的模块设置重新打开 LiquidGlass。", 13, MUTED, false), 2);
        add(body, text("使用指南", 19, INK, true), 24);
        add(body, text("在 LSPosed 中启用模块，勾选需要的应用并重启该应用。开关在各自的设置页里。", 14, MUTED, false), 7);
        LinearLayout wx = card();
        add(wx, text("微信", 18, BLUE, true), 0);
        route(wx, "首页悬浮底栏", "我 → 设置 → 界面与显示", "在「支持横屏模式」下方开启。");
        divider(wx);
        route(wx, "聊天悬浮输入栏", "我 → 设置 → 聊天", "在「可按住 转文字」下方单独开启。");
        LinearLayout qq = card();
        add(qq, text("QQ", 18, BLUE, true), 0);
        route(qq, "首页悬浮底栏", "头像 → 设置 → 通用 → 主页底部导航栏设置", "在「频道」下方开启。");
        divider(qq);
        route(qq, "聊天悬浮输入栏", "头像 → 设置 → 通用 → 主页底部导航栏设置", "单独控制返回键、菜单、输入框和下方工具栏的玻璃效果。");
        add(body, text("微信点「底栏图标和文字颜色」，QQ 点「底栏和发送键颜色」。可选预设色或输入 #RRGGBB，两个应用分别保存。", 13, MUTED, false), 16);
    }

    private void updateLauncherAction() {
        ComponentName alias = new ComponentName(this, SettingsActivity.class.getPackage().getName() + ".Launcher");
        boolean hidden = getPackageManager().getComponentEnabledSetting(alias)
                == PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
        launcherAction.setText(hidden ? "恢复桌面图标" : "隐藏桌面图标");
        launcherAction.setOnClickListener(v -> {
            if (hidden) {
                setLauncherHidden(alias, false);
                return;
            }
            GlassDialog dialog = new GlassDialog(this, dark, "隐藏桌面图标？");
            dialog.panel.addView(dialog.label("请先确认能从 LSPosed 的 LiquidGlass 模块设置打开本页。隐藏后可在这里恢复图标，模块功能不受影响。", 15, dialog.ink));
            dialog.button("取消", false, null);
            dialog.button("隐藏", true, () -> setLauncherHidden(alias, true));
            dialog.show();
        });
    }

    private void setLauncherHidden(ComponentName alias, boolean hidden) {
        try {
            getPackageManager().setComponentEnabledSetting(alias, hidden
                    ? PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP);
            updateLauncherAction();
            Toast.makeText(this, "已更新，桌面可能需要稍后刷新", Toast.LENGTH_SHORT).show();
        } catch (IllegalArgumentException | SecurityException e) {
            Toast.makeText(this, "无法更改桌面图标", Toast.LENGTH_SHORT).show();
        }
    }

    private void recordFrameworkFailure(String reason) {
        Diagnostics.prefs(this).edit().putString("frameworkFailure", Diagnostics.now() + " · " + reason
                + "\n" + Diagnostics.environment(this)).apply();
    }

    private void updateReports() {
        String errors = Diagnostics.failures(this);
        boolean manual = Diagnostics.prefs(this).contains("manual");
        failure.setText(!errors.isEmpty() ? "已自动记录异常" : manual ? "已保存手动报告" : "暂无异常记录");
        viewReport.setVisibility(manual || !errors.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void collectReport() {
        collect.setEnabled(false);
        collect.setText("正在收集…");
        viewReport.setEnabled(false);
        String state = status.getText().toString();
        android.content.Context app = getApplicationContext();
        IO.execute(() -> {
            String report = Diagnostics.collect(app, state);
            Diagnostics.prefs(app).edit().putString("manual", report).apply();
            MAIN.post(() -> {
                if (isDestroyed() || isFinishing()) return;
                collect.setEnabled(true);
                collect.setText("收集信息");
                viewReport.setEnabled(true);
                if (hasWindowFocus()) showReport();
            });
        });
    }

    private void showReport() {
        String errors = Diagnostics.failures(this);
        String manual = Diagnostics.prefs(this).getString("manual", "");
        String report = (errors.isEmpty() ? "" : "自动记录\n" + errors + "\n\n")
                + (manual.isEmpty() ? "" : "手动报告（采集时的构建与状态）\n" + manual);
        GlassDialog dialog = new GlassDialog(this, dark, "适配信息");
        TextView contents = text(report.trim(), 14, INK, false);
        contents.setLineSpacing(dp(3), 1);
        contents.setTextIsSelectable(true);
        contents.setPadding(dp(14), dp(12), dp(14), dp(12));
        contents.setBackground(dialog.round(dialog.inset, 18));
        dialog.panel.addView(contents, -1, -2);
        dialog.button("清空", false, () -> {
            Diagnostics.prefs(this).edit().clear().apply();
            updateReports();
        });
        dialog.button("关闭", false, null);
        dialog.button("复制", true, () -> {
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("LiquidGlass", report));
            Toast.makeText(this, "适配信息已复制", Toast.LENGTH_SHORT).show();
        });
        dialog.show();
    }

    private void route(LinearLayout card, String title, String path, String note) {
        add(card, text(title, 16, INK, true), 12);
        add(card, text(path, 14, INK, false), 6);
        add(card, text(note, 13, MUTED, false), 3);
    }

    int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }
    LinearLayout horizontal() {
        LinearLayout layout = new LinearLayout(this);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }
    LinearLayout card() {
        LinearLayout card = column();
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(dark ? 0xff192638 : Color.WHITE);
        bg.setCornerRadius(dp(19));
        card.setBackground(bg);
        card.setPadding(dp(18), dp(17), dp(18), dp(18));
        add(body, card, 14);
        return card;
    }
    void divider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(dark ? 0xff304157 : 0xffe5edf8);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, 1);
        params.topMargin = dp(15);
        parent.addView(line, params);
    }
    void add(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(top);
        parent.addView(child, params);
    }
    TextView action(String title) {
        TextView button = text(title, 15, BLUE, true);
        button.setBackground(null);
        button.setForeground(null);
        button.setOnFocusChangeListener((view, focused) ->
                button.setTextColor(focused ? INK : BLUE));
        button.setMinHeight(dp(48));
        button.setGravity(Gravity.CENTER_VERTICAL);
        button.setFocusable(true);
        return button;
    }
    TextView text(String value, float size, int color, boolean bold) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextSize(size);
        label.setTextColor(color);
        label.setLineSpacing(0, 1.1f);
        if (bold) label.setTypeface(Typeface.DEFAULT_BOLD);
        return label;
    }
}
