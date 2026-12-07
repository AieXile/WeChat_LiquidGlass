package io.github.liuran001.mmliquidglass;

import android.content.Context;

/* JADX INFO: loaded from: classes.dex */
final class GlassConfig {
    static final float BAR_VERTICAL_INSET_DP = 2.0f;
    static final float BAR_WIDTH_FRACTION = 0.74f;
    static final String BLACK_TABS = "black_tabs";
    static final String MODULE_PREFS = "appearance";
    private static final String PREFS = "wx_liquid_glass_cfg";
    static volatile int barOffsetDp = 18;
    static volatile boolean blackTabs;

    private GlassConfig() {
    }

    static void load(Context context) {
        try {
            barOffsetDp = context.getSharedPreferences(PREFS, 0).getInt("barOffsetDp", barOffsetDp);
        } catch (Throwable th) {
            LiquidGlassModule.logErr("config load failed", th);
        }
    }
}
