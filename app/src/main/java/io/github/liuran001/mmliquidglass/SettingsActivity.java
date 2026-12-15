package io.github.liuran001.mmliquidglass;

import android.app.Activity;
import android.content.Intent;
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
    static final int BLUE = 0xff1666df, INK = 0xff102745, MUTED = 0xff546a84, BG = 0xfff2f7ff;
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
    TextView status, version;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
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
        active = new WeakReference<>(this);
        update();
        refresh();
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
        add(body, text("开启首页悬浮底栏后，可在同一页将底栏图标和文字设为黑色。两款应用分别保存设置。", 13, MUTED, false), 16);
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
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(19));
        card.setBackground(bg);
        card.setPadding(dp(18), dp(17), dp(18), dp(18));
        add(body, card, 14);
        return card;
    }
    void divider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(0xffe5edf8);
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
