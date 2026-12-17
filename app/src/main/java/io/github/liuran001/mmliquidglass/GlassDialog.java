package io.github.liuran001.mmliquidglass;

import android.app.Dialog;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

// Resource-free so the same controls work in the module and in both host contexts.
final class GlassDialog extends Dialog {
    final int ink, accent, muted, surface, inset;
    final LinearLayout panel, actions;
    final boolean dark;

    static boolean night(Context context) {
        return (context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    GlassDialog(Context context, boolean dark, String title) {
        super(context, dark ? android.R.style.Theme_Material_Dialog_NoActionBar
                : android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        this.dark = dark;
        ink = dark ? 0xffeff5ff : 0xff102745;
        accent = dark ? 0xff86bbff : 0xff1666df;
        muted = dark ? 0xffb2c2d9 : 0xff546a84;
        surface = dark ? 0xff192638 : Color.WHITE;
        inset = dark ? 0xff25364e : 0xffedf4ff;
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(.42f);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        LinearLayout root = new LinearLayout(getContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(round(surface, 26));
        root.setClipToOutline(true);
        root.setPadding(dp(20), dp(20), dp(20), dp(16));
        TextView heading = label(title, 19, ink);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        if (android.os.Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        heading.setPadding(0, 0, 0, dp(12));
        root.addView(heading, -1, -2);
        ScrollView scroll = new ScrollView(getContext());
        panel = new LinearLayout(getContext());
        panel.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(panel);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -2, 1));
        actions = new LinearLayout(getContext());
        actions.setPadding(0, dp(14), 0, 0);
        root.addView(actions, -1, -2);
        setContentView(root);
        setCanceledOnTouchOutside(true);
    }

    @Override public void show() {
        super.show();
        int width = getContext().getResources().getDisplayMetrics().widthPixels;
        getWindow().setLayout(Math.min(dp(420), width - dp(32)), -2);
    }

    TextView button(String text, boolean primary, Runnable onClick) {
        TextView button = label(text, 15, primary ? Color.WHITE : accent);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(48));
        button.setFocusable(true);
        button.setBackground(round(primary ? 0xff1666df : inset, 24));
        button.setOnClickListener(v -> {
            if (onClick != null) onClick.run();
            dismiss();
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, text.length() > 2 ? 1.35f : 1);
        if (actions.getChildCount() > 0) params.setMarginStart(dp(8));
        actions.addView(button, params);
        return button;
    }

    TextView label(String text, int size, int color) {
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    GradientDrawable round(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    int dp(int n) { return Math.round(n * getContext().getResources().getDisplayMetrics().density); }
}
