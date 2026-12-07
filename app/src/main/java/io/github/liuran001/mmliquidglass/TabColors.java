package io.github.liuran001.mmliquidglass;

import android.graphics.ColorFilter;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LightingColorFilter;

/* JADX INFO: loaded from: classes.dex */
final class TabColors {
    static final ColorFilter NEUTRAL = monochrome(0.213f, 0.715f, 0.072f, 0.0f);
    private static final ColorFilter BLACK = new LightingColorFilter(0, 0);
    private static final ColorFilter QQ_BLACK = monochrome(0.426f, 1.43f, 0.144f, -255.0f);

    private TabColors() {
    }

    static ColorFilter black(HostApp hostApp) {
        return hostApp == HostApp.QQ ? QQ_BLACK : BLACK;
    }

    private static ColorFilter monochrome(float f, float f2, float f3, float f4) {
        return new ColorMatrixColorFilter(new float[]{f, f2, f3, 0.0f, f4, f, f2, f3, 0.0f, f4, f, f2, f3, 0.0f, f4, 0.0f, 0.0f, 0.0f, 1.0f, 0.0f});
    }
}
