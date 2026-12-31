package io.github.liuran001.mmliquidglass;

import android.content.Context;
import android.content.SharedPreferences;

/* JADX INFO: loaded from: classes.dex */
final class GlassConfig {
    static final float BAR_VERTICAL_INSET_DP = 2.0f;
    static final float BAR_WIDTH_FRACTION = 0.74f;
    static final String BLACK_TABS = "black_tabs";
    static final String FLOATING_TABS = "floating_tabs";
    static final String FLOATING_CHAT = "floating_chat";
    static final String MODULE_PREFS = "appearance";
    private static final String PREFS = "wx_liquid_glass_cfg";
    static volatile int barOffsetDp = 18;
    private static final String TAB_COLOR = "tab_color";
    static volatile int tabColor;
    static volatile boolean floatingTabs = true;
    static volatile boolean floatingChat = true;
    private static boolean defaultBlack;
    private static SharedPreferences local;

    static synchronized boolean chatEnabled() { return local != null && floatingChat; }

    private GlassConfig() {
    }

    // Each host owns its own preference file. The LSPosed value is the legacy default.
    static synchronized void load(Context context) {
        if (local != null) return;
        try {
            local = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            barOffsetDp = local.getInt("barOffsetDp", barOffsetDp);
            floatingTabs = local.getBoolean(FLOATING_TABS, true);
            floatingChat = local.getBoolean(FLOATING_CHAT, true);
            readColor();
        } catch (Throwable th) {
            local = null;
            LiquidGlassModule.logErr("config load failed", th);
        }
    }

    static synchronized void setDefaultBlack(boolean value) {
        defaultBlack = value;
        readColor();
    }

    private static void readColor() {
        boolean black = local == null ? defaultBlack : local.getBoolean(BLACK_TABS, defaultBlack);
        tabColor = local != null && local.contains(TAB_COLOR)
                ? TabTint.resolve(local.getInt(TAB_COLOR, 0), black)
                : black ? TabTint.BLACK : TabTint.ORIGINAL;
    }

    static synchronized void saveColor(int color) {
        if (local == null) return;
        local.edit().putInt(TAB_COLOR, color).apply();
        tabColor = color;
    }

    static synchronized void save(String key, boolean value) {
        local.edit().putBoolean(key, value).apply();
        if (FLOATING_TABS.equals(key)) floatingTabs = value;
        if (FLOATING_CHAT.equals(key)) floatingChat = value;
    }
}
