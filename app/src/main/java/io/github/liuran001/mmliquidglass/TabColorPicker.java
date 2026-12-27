package io.github.liuran001.mmliquidglass;

import android.content.res.ColorStateList;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.view.ViewGroup;
import android.widget.SeekBar;
import android.widget.TextView;

final class TabColorPicker {
    private static final int[] PALETTE = {
        0xff000000, 0xff566579, 0xffffffff, 0xff07c160, 0xff009688,
        0xff1677ff, 0xff7653cf, 0xffe34784, 0xffe44d37, 0xffef9622
    };
    private final SeekBar[] sliders = new SeekBar[3];
    private final EditText code;
    private final GradientDrawable preview = new GradientDrawable();
    private final float density;
    private final GlassDialog dialog;
    private final FrameLayout[] swatches = new FrameLayout[PALETTE.length];
    private boolean syncing;

    static void open(View row, Runnable refresh) {
        if (!HostSettings.colorEnabled() || !row.isAttachedToWindow()) return;
        try {
            new TabColorPicker(row, refresh);
        } catch (RuntimeException e) {
            HostDiagnostics.record(row, DiagnosticEvent.COLOR_ERROR);
            LiquidGlassModule.logErr("color dialog unavailable", e);
        }
    }

    private static Boolean rowIsDark(View row) {
        if (row instanceof TextView && HostSettings.colorLabel().contentEquals(((TextView) row).getText()))
            return Color.luminance(((TextView) row).getCurrentTextColor()) > .5;
        if (row instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) row;
            for (int i = 0; i < group.getChildCount(); i++) {
                Boolean result = rowIsDark(group.getChildAt(i));
                if (result != null) return result;
            }
        }
        return null;
    }

    private TabColorPicker(View row, Runnable refresh) {
        Boolean dark = rowIsDark(row);
        dialog = new GlassDialog(row.getContext(), dark != null ? dark : GlassDialog.night(row.getContext()),
                HostSettings.colorLabel());
        Context context = dialog.getContext();
        density = context.getResources().getDisplayMetrics().density;
        LinearLayout panel = dialog.panel;
        LinearLayout line = line(panel);
        line.setBackground(dialog.round(dialog.inset, 22));
        line.setPadding(dp(10), dp(6), dp(12), dp(6));
        View sample = new View(context);
        preview.setCornerRadius(dp(18));
        preview.setStroke(dp(1), 0x30808080);
        sample.setBackground(preview);
        line.addView(sample, dp(36), dp(36));
        code = new EditText(context);
        code.setBackground(null);
        code.setTextColor(dialog.ink);
        code.setTextSize(18);
        code.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        code.setMinHeight(dp(44));
        code.setSingleLine();
        code.setHint("#RRGGBB");
        code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        code.setContentDescription("六位十六进制颜色代码");
        LinearLayout.LayoutParams field = new LinearLayout.LayoutParams(0, -2, 1);
        field.setMarginStart(dp(12));
        line.addView(code, field);
        TextView hint = dialog.label("", 13, dialog.muted);
        hint.setPadding(dp(4), dp(8), 0, dp(6));
        hint.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        panel.addView(hint);
        for (int i = 0; i < PALETTE.length; i++) {
            if (i % 5 == 0) line = line(panel);
            int color = PALETTE[i];
            FrameLayout swatch = swatches[i] = new FrameLayout(context);
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setSize(dp(32), dp(32));
            circle.setColor(color);
            circle.setStroke(dp(1), 0x38808080);
            View dot = new View(context);
            dot.setBackground(circle);
            swatch.addView(dot, new FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER));
            swatch.setContentDescription(TabTint.label(color));
            swatch.setFocusable(true);
            swatch.setOnClickListener(v -> select(color));
            line.addView(swatch, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        for (int i = 0; i < sliders.length; i++) {
            line = line(panel);
            TextView label = dialog.label(new String[]{"红", "绿", "蓝"}[i], 14, dialog.muted);
            line.addView(label);
            SeekBar slider = sliders[i] = new SeekBar(context);
            slider.setMax(255);
            ColorStateList tint = ColorStateList.valueOf(new int[]{0xffed5262, 0xff12b981, 0xff3184ff}[i]);
            slider.setThumbTintList(tint);
            slider.setProgressTintList(tint);
            slider.setProgressBackgroundTintList(ColorStateList.valueOf(dialog.dark ? 0xff415470 : 0xffdae7fb));
            slider.setContentDescription(label.getText());
            slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onStartTrackingTouch(SeekBar bar) {}
                @Override public void onStopTrackingTouch(SeekBar bar) {}
                @Override public void onProgressChanged(SeekBar bar, int value, boolean user) {
                    if (user && !syncing) select(Color.rgb(sliders[0].getProgress(),
                            sliders[1].getProgress(), sliders[2].getProgress()));
                }
            });
            line.addView(slider, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        dialog.button("跟随应用", false, () -> save(row, TabTint.ORIGINAL, refresh));
        dialog.button("取消", false, null);
        TextView confirm = dialog.button("确定", true, () -> save(row, TabTint.parse(code.getText().toString()), refresh));
        View.OnAttachStateChangeListener cleanup = new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) { dialog.dismiss(); }
        };
        dialog.setOnDismissListener(d -> row.removeOnAttachStateChangeListener(cleanup));
        dialog.show();
        row.addOnAttachStateChangeListener(cleanup);
        code.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                int color = TabTint.parse(s.toString());
                boolean valid = color != TabTint.ORIGINAL;
                confirm.setEnabled(valid);
                confirm.setAlpha(valid ? 1f : .4f);
                hint.setTextColor(valid ? dialog.muted : dialog.dark ? 0xffff98a2 : 0xffbf2940);
                hint.setText(!valid ? "请输入六位色码，如 #1677FF" : TabTint.nightInk(color) != color
                        ? "深色模式下自动提亮至 " + TabTint.label(TabTint.nightInk(color))
                        : "点选预设色，或拖动滑杆微调");
                for (int i = 0; i < PALETTE.length; i++) {
                    boolean selected = PALETTE[i] == color;
                    swatches[i].setSelected(selected);
                    if (!selected) {
                        swatches[i].setForeground(null);
                        continue;
                    }
                    GradientDrawable ring = dialog.round(Color.TRANSPARENT, 22);
                    ring.setShape(GradientDrawable.OVAL);
                    ring.setSize(dp(41), dp(41));
                    ring.setStroke(dp(2), dialog.accent);
                    swatches[i].setForegroundGravity(Gravity.CENTER);
                    swatches[i].setForeground(ring);
                }
                if (!valid) return;
                preview.setColor(color);
                syncing = true;
                for (int i = 0; i < 3; i++) sliders[i].setProgress((color >>> (16 - 8 * i)) & 255);
                syncing = false;
            }
        });
        select(GlassConfig.tabColor == TabTint.ORIGINAL ? TabTint.BLACK : GlassConfig.tabColor);
    }

    private static void save(View row, int color, Runnable refresh) {
        GlassConfig.saveColor(color);
        HostDiagnostics.record(row, DiagnosticEvent.COLOR);
        LiquidGlassInstaller.invalidateAppearance();
        refresh.run();
    }

    private void select(int color) {
        code.setText(TabTint.label(color));
        code.setSelection(code.length());
    }

    private int dp(int n) { return Math.round(n * density); }

    private static LinearLayout line(LinearLayout parent) {
        LinearLayout line = new LinearLayout(parent.getContext());
        line.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(line, -1, -2);
        return line;
    }
}
