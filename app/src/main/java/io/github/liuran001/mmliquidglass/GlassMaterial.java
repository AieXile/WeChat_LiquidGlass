package io.github.liuran001.mmliquidglass;

import android.annotation.TargetApi;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RenderEffect;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;

/* JADX INFO: loaded from: classes.dex */
final class GlassMaterial {
    private static final float BLUR_DP = 8.0f;
    private static final float SATURATION = 1.5f;

    static int surfaceColor(boolean z) {
        return z ? 0x66121212 : 0x66fafafa;
    }

    private GlassMaterial() {
    }

    @TargetApi(31)
    static RenderEffect frost(float f) {
        ColorMatrix colorMatrix = new ColorMatrix();
        colorMatrix.setSaturation(SATURATION);
        RenderEffect renderEffectCreateColorFilterEffect = RenderEffect.createColorFilterEffect(new ColorMatrixColorFilter(colorMatrix));
        float f2 = f * BLUR_DP;
        return RenderEffect.createBlurEffect(f2, f2, renderEffectCreateColorFilterEffect, Shader.TileMode.CLAMP);
    }

    // Used by the API 31+ panel and composer paths.
    @TargetApi(31)
    static final class Rim {
        private static final String SOURCE = "uniform float2 size;\nhalf4 main(float2 coord) {\n    float2 halfSize = size * 0.5;\n    float2 p = coord - halfSize;\n    float radius = min(halfSize.x, halfSize.y);\n    float2 axis = halfSize - float2(radius);\n    float2 normal = p - clamp(p, -axis, axis);\n    normal *= inversesqrt(max(dot(normal, normal), 0.0001));\n    half light = half(abs(dot(normal, float2(0.707107, 0.707107))));\n    return half4(light);\n}\n";
        private int height;
        private final float inset;
        private final Paint paint;
        private final RuntimeShader shader;
        private int width;

        Rim(float f) {
            RuntimeShader runtimeShader;
            Paint paint = new Paint(1);
            this.paint = paint;
            float f2 = f * 0.25f;
            this.inset = f2;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(f2 * 2.0f);
            paint.setBlendMode(BlendMode.PLUS);
            if (Build.VERSION.SDK_INT >= 33) {
                try {
                    runtimeShader = new RuntimeShader(SOURCE);
                } catch (IllegalArgumentException e) {
                    LiquidGlassModule.logErr("rim shader rejected", e);
                    runtimeShader = null;
                }
            } else {
                runtimeShader = null;
            }
            this.shader = runtimeShader;
        }

        void draw(Canvas canvas, int i, int i2, float f, float f2) {
            if (f <= this.inset || f2 <= 0.0f) {
                return;
            }
            if (i != this.width || i2 != this.height) {
                this.width = i;
                this.height = i2;
                RuntimeShader runtimeShader = this.shader;
                if (Build.VERSION.SDK_INT >= 33 && runtimeShader != null) {
                    runtimeShader.setFloatUniform("size", i, i2);
                    this.paint.setShader(this.shader);
                } else {
                    this.paint.setShader(new LinearGradient(0.0f, 0.0f, i, i2, new int[]{-1, 1442840575, -1}, (float[]) null, Shader.TileMode.CLAMP));
                }
            }
            this.paint.setAlpha(Math.round(f2 * 255.0f));
            float f3 = this.inset;
            float f4 = f - f3;
            canvas.drawRoundRect(f3, f3, i - f3, i2 - f3, f4, f4, this.paint);
        }
    }
}
