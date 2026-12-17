package io.github.liuran001.mmliquidglass;

import android.graphics.ColorFilter;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LightingColorFilter;

/* JADX INFO: loaded from: classes.dex */
final class TabColors {
    static final ColorFilter NEUTRAL = monochrome(0.213f, 0.715f, 0.072f, 0.0f);
    private static int cachedColor;
    private static ColorFilter flat, selectedQQ;

    private TabColors() {}

    static ColorFilter tint(int color, boolean selected) {
        if (cachedColor != color || flat == null) {
            cachedColor = color;
            flat = new LightingColorFilter(0, color);
            selectedQQ = null;
        }
        if (!selected) return flat;
        if (selectedQQ == null) selectedQQ = new ColorMatrixColorFilter(TabTint.qqSelectedMatrix(color));
        return selectedQQ;
    }

    private static ColorFilter monochrome(float f, float f2, float f3, float f4) {
        return new ColorMatrixColorFilter(new float[]{f, f2, f3, 0.0f, f4, f, f2, f3, 0.0f, f4, f, f2, f3, 0.0f, f4, 0.0f, 0.0f, 0.0f, 1.0f, 0.0f});
    }
}
