package io.github.liuran001.mmliquidglass;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

final class WeChatSettings implements ViewTreeObserver.OnGlobalLayoutListener, View.OnAttachStateChangeListener {
    private static final String SWITCH = "com.tencent.mm.ui.widget.MMSwitchBtn";
    private static final int WATCHER = 0x7f5a0004;
    private final ViewGroup list;
    private final boolean chat;
    private LinearLayout anchor;
    private LinearLayout panel;
    private String selectedLabel;

    private WeChatSettings(ViewGroup list, boolean chat) {
        this.list = list;
        this.chat = chat;
    }

    static void bind(ViewGroup list, String page) {
        if (!"界面与显示".equals(page) && !"聊天".equals(page)) return;
        if (list.getTag(WATCHER) != null) return;
        WeChatSettings watcher = new WeChatSettings(list, "聊天".equals(page));
        list.setTag(WATCHER, watcher);
        list.addOnAttachStateChangeListener(watcher);
        list.getViewTreeObserver().addOnGlobalLayoutListener(watcher);
        watcher.onGlobalLayout();
    }

    @Override public void onViewAttachedToWindow(View view) {}
    @Override public void onViewDetachedFromWindow(View view) { dispose(); }

    private void dispose() {
        list.setTag(WATCHER, null);
        list.removeOnAttachStateChangeListener(this);
        ViewTreeObserver observer = list.getViewTreeObserver();
        if (observer.isAlive()) observer.removeOnGlobalLayoutListener(this);
        if (anchor != null) anchor.removeView(panel);
        anchor = panel = null;
    }

    // The outer vertical container belongs to one recycled preference. Its original
    // clickable content and switch keep their own layout, listener and touch targets.
    @Override public void onGlobalLayout() {
        try {
            LinearLayout candidate = null;
            TextView title = null;
            int best = 0;
            boolean ambiguous = false;
            for (int i = 0; i < list.getChildCount(); i++) {
                View child = list.getChildAt(i);
                if (!(child instanceof LinearLayout) || ((LinearLayout) child).getOrientation() != LinearLayout.VERTICAL) continue;
                View label = child.findViewById(android.R.id.title);
                if (!(label instanceof TextView)) continue;
                TextView text = (TextView) label;
                if (selectedLabel != null && !selectedLabel.contentEquals(text.getText())) continue;
                int priority = WeChatPreferences.priority(chat, text.getText());
                if (priority == 0 || priority < best || HostSettings.find(child, SWITCH) == null) continue;
                ambiguous = priority == best;
                best = priority;
                title = text;
                candidate = (LinearLayout) child;
            }
            if (ambiguous) {
                ViewTrace.capture(list, DiagnosticEvent.SETTINGS_TREE);
                HostDiagnostics.record(list, DiagnosticEvent.SETTINGS_ERROR);
                dispose();
                return;
            }
            if (candidate == null && anchor == null && list.getChildCount() > 0)
                ViewTrace.capture(list, DiagnosticEvent.SETTINGS_TREE);
            if (candidate == anchor && (anchor == null || panel.getParent() == anchor)) return;
            if (anchor != null) anchor.removeView(panel);
            anchor = panel = null;
            if (candidate == null) return;
            View sample = HostSettings.find(candidate, SWITCH);
            if (sample == null || sample.getWidth() == 0) return;
            LinearLayout group = new LinearLayout(list.getContext());
            group.setOrientation(LinearLayout.VERTICAL);
            if (chat) {
                add(group, title, sample, HostSettings.CHAT, GlassConfig.FLOATING_CHAT, GlassConfig.floatingChat);
                add(group, title, sample, HostSettings.TITLE_CAPSULE, GlassConfig.TITLE_CAPSULE, GlassConfig.titleCapsule);
                add(group, title, sample, HostDiagnostics.OPTION, null, false);
                HostDiagnostics.record(list, DiagnosticEvent.WX_CHAT_OPTION);
            } else {
                add(group, title, sample, HostSettings.TABS, GlassConfig.FLOATING_TABS, GlassConfig.floatingTabs);
                add(group, title, sample, HostSettings.COLOR, null, false);
                enableColor(group, GlassConfig.floatingTabs);
            }
            candidate.addView(group, -1, -2);
            // Keep the chosen row stable when RecyclerView recycles other switches.
            selectedLabel = title.getText().toString();
            anchor = candidate;
            panel = group;
            if (!chat) HostDiagnostics.record(list, DiagnosticEvent.SETTINGS);
            LiquidGlassModule.log(4, "WeChat native rows added: " + selectedLabel);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            dispose();
            LiquidGlassModule.logErr("WeChat settings unavailable", e);
            HostDiagnostics.record(list, DiagnosticEvent.SETTINGS_ERROR);
        }
    }

    private static void enableColor(LinearLayout group, boolean enabled) {
        ViewGroup row = (ViewGroup) group.getChildAt(group.getChildCount() - 1);
        row.setEnabled(enabled);
        row.getChildAt(0).setAlpha(enabled ? 1f : 0.38f);
        row.getChildAt(1).setAlpha(enabled ? 1f : 0.38f);
        row.getChildAt(1).setEnabled(enabled);
    }

    private static void add(LinearLayout group, TextView source, View sample, String label, String key,
            boolean initial) throws ReflectiveOperationException {
        Context context = sample.getContext();
        float density = context.getResources().getDisplayMetrics().density;
        int inset = Math.round(16 * density);
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(inset, 0, inset, 0);
        row.setMinimumHeight(Math.round(56 * density));
        Drawable background = null;
        for (View view = source; view.getParent() instanceof View; view = (View) view.getParent()) {
            if (view.getParent().getClass().getName().endsWith("RecyclerView")) break;
            if (view.getBackground() != null) background = view.getBackground();
        }
        if (background != null && background.getConstantState() != null) {
            row.setBackground(background.getConstantState().newDrawable(context.getResources()).mutate());
        } else {
            row.setBackgroundColor(android.graphics.Color.luminance(source.getCurrentTextColor()) > 0.5 ? 0xff191919 : 0xffffffff);
        }
        // The native anchor already draws its bottom hairline. Keep the inset opaque.
        if (group.getChildCount() != 0) {
            LinearLayout divider = new LinearLayout(context);
            divider.setBackgroundColor(android.graphics.Color.luminance(source.getCurrentTextColor()) > .5
                    ? 0xff191919 : 0xffffffff);
            divider.setPaddingRelative(inset, 0, 0, 0);
            View line = new View(context);
            line.setBackgroundColor(android.graphics.Color.luminance(source.getCurrentTextColor()) > .5
                    ? 0x19ffffff : 0x1a000000);
            divider.addView(line, -1, 1);
            group.addView(divider, -1, 1);
        }
        TextView title = new TextView(context);
        title.setText(label);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, source.getTextSize());
        title.setTextColor(source.getTextColors());
        title.setTypeface(source.getTypeface());
        title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

        if (key == null) {
            TextView value = new TextView(context);
            value.setTextColor(source.getTextColors());
            value.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(value);
            if (HostDiagnostics.OPTION.equals(label)) {
                value.setText("查看  ›");
                row.setContentDescription(label);
                row.setFocusable(true);
                row.setOnClickListener(HostDiagnostics::show);
                group.addView(row, -1, -2);
                return;
            }
            Runnable refresh = () -> {
                String summary = TabTint.label(GlassConfig.tabColor) + "  ›";
                value.setText(summary);
                row.setContentDescription(label + "，" + TabTint.label(GlassConfig.tabColor));
            };
            refresh.run();
            row.setFocusable(true);
            row.setOnClickListener(v -> TabColorPicker.open(v, refresh));
            group.addView(row, -1, -2);
            return;
        }
        Class<?> type = sample.getClass();
        View toggle = (View) type.getConstructor(Context.class).newInstance(context);
        type.getMethod("setCheck", boolean.class).invoke(toggle, initial);
        Method setter = null;
        for (Method method : type.getMethods()) {
            if ("setSwitchListener".equals(method.getName()) && method.getParameterCount() == 1) {
                setter = method;
                break;
            }
        }
        if (setter == null) throw new NoSuchMethodException("setSwitchListener");
        Class<?> listener = setter.getParameterTypes()[0];
        Method callback = listener.getMethod("onStatusChange", boolean.class);
        boolean[] checked = {initial};
        setter.invoke(toggle, Proxy.newProxyInstance(listener.getClassLoader(), new Class<?>[]{listener},
                (proxy, method, args) -> {
                    if (method.equals(callback)) {
                        checked[0] = (Boolean) args[0];
                        HostSettings.change(key, checked[0]);
                        if (GlassConfig.FLOATING_TABS.equals(key)) enableColor(group, checked[0]);
                    } else if ("hashCode".equals(method.getName())) return System.identityHashCode(proxy);
                    else if ("equals".equals(method.getName())) return proxy == args[0];
                    else if ("toString".equals(method.getName())) return key;
                    return null;
                }));
        toggle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(toggle, sample.getWidth(), sample.getHeight());
        row.setContentDescription(label);
        row.setFocusable(true);
        row.setOnClickListener(v -> toggle.performClick());
        row.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View view, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(view, info);
                info.setClassName("android.widget.Switch");
                info.setCheckable(true);
                info.setChecked(checked[0]);
            }
        });
        group.addView(row, -1, -2);
    }
}
