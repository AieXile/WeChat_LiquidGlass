package io.github.liuran001.mmliquidglass;

import android.annotation.TargetApi;
import android.graphics.*;
import android.os.Build;

// The source is recorded
// before any glass or icons, so adjacent controls never sample each other.
final class KyantGlassRenderer {
    static final int BUTTON = 0, BAR = 1, PANEL = 2, HEADER_BUTTON = 3;
    private final float dp;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final Path shadowCaster = new Path();
    private final ComposerContour contour = new ComposerContour();
    private final float[] corners = new float[8];
    private final Surface[] surfaces = new Surface[7];
    private Paint shadow;
    private Paint headerShadowMask;
    private final boolean inlineShadow;
    private boolean failed;

    KyantGlassRenderer(float dp) {
        this(dp, true);
    }

    KyantGlassRenderer(float dp, boolean inlineShadow) {
        this.inlineShadow = inlineShadow;
        this.dp = dp;
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1f, dp));
    }

    void addControl(int slot, RectF rect, float radius, float[] light, GlassButtonInteraction fx) {
        contour.add(slot, rect, radius, light, fx.glowAmount(), fx.dragReach(dp));
    }

    void drawComposer(Canvas canvas, RenderNode raw, int pad, ComposerMorph motion, boolean night) {
        float left = motion.toggleNeckDp() * dp, right = motion.neckDp() * dp;
        for (int i = contour.take(); i < ComposerContour.COUNT; i = contour.take()) {
            int hot = contour.build(i, left, right);
            int kind = i == 0 ? BAR : BUTTON;
            if (contour.path.isEmpty()) {
                draw(canvas, i, kind, raw, pad, contour.rect[i], contour.radius[i], night, 0f,
                        contour.light[i], contour.glow[i]);
            } else {
                drawSurface(canvas, i, kind, raw, pad, contour.bounds, 0f, night, 0f,
                        contour.light[hot], contour.glow[hot], contour.path, false);
            }
        }
    }

    void draw(Canvas canvas, int slot, int kind, RenderNode raw, int pad, RectF rect,
              float radius, boolean night, float luminance, float[] light, float glow) {
        drawRounded(canvas, slot, kind, raw, pad, rect, radius, night, luminance, light, glow, false);
    }

    // WeChat titles use the side buttons' rim. HEADER_BUTTON already insets
    // the shadow caster independently of the highlight. Keep QQ as before.
    void drawTitle(Canvas canvas, RenderNode raw, int pad, RectF rect, boolean night) {
        drawRounded(canvas, 6, HEADER_BUTTON, raw, pad, rect, rect.height() * .5f,
                night, 0f, null, 0f, LiquidGlassModule.app() == HostApp.QQ);
    }

    void drawServiceControl(Canvas canvas, int slot, int kind, RenderNode raw, int pad, RectF rect,
                            boolean night, float[] light, float glow) {
        drawRounded(canvas, slot, kind, raw, pad, rect, rect.height() * .5f, night, 0f, light, glow, true);
    }

    private void drawRounded(Canvas canvas, int slot, int kind, RenderNode raw, int pad, RectF rect,
                             float radius, boolean night, float luminance, float[] light, float glow,
                             boolean seamless) {
        if (rect.width() < 1 || rect.height() < 1) return;
        float w = rect.width(), h = rect.height();
        float r = Math.min(radius, Math.min(w,h) * .5f);
        clip.rewind();
        if (kind == PANEL) {
            corners[0] = corners[1] = corners[2] = corners[3] = r;
            clip.addRoundRect(0, 0, w, h, corners, Path.Direction.CW);
        } else {
            clip.addRoundRect(0, 0, w, h, r, r, Path.Direction.CW);
        }
        drawSurface(canvas, slot, kind, raw, pad, rect, kind == BAR && r == h * .5f ? 0f : r,
                night, luminance, light, glow, clip, seamless);
    }

    private void drawSurface(Canvas canvas, int slot, int kind, RenderNode raw, int pad,
                             RectF rect, float r, boolean night, float luminance,
                             float[] light, float glow, Path outline, boolean seamless) {
        float w = rect.width(), h = rect.height();
        int save = canvas.save();
        try {
            canvas.translate(rect.left, rect.top);
            Surface surface = null;
            if (!failed && Build.VERSION.SDK_INT >= 31 && raw != null && canvas.isHardwareAccelerated()) {
                try {
                    if (inlineShadow && kind != PANEL) {
                        if (shadow == null) shadow = KyantLens.shadowPaint(dp);
                        int outside = canvas.save();
                        try {
                            canvas.clipOutPath(outline);
                            // setShadowLayer also paints an opaque source. Its antialiased
                            // edge can leak through the inverse clip at fractional pixels.
                            // Inset only the caster, keeping the glass and its clip intact.
                            Path caster = outline;
                            if (kind == HEADER_BUTTON || seamless) {
                                float radius = Math.min(w, h) * .5f;
                                float inset = Math.min(2f, radius * .5f);
                                shadowCaster.rewind();
                                shadowCaster.addRoundRect(inset, inset, w - inset, h - inset,
                                        radius - inset, radius - inset, Path.Direction.CW);
                                caster = shadowCaster;
                            }
                            if (kind == HEADER_BUTTON) drawHeaderShadow(canvas, caster, rect);
                            else canvas.drawPath(caster, shadow);
                        } finally {
                            canvas.restoreToCount(outside);
                        }
                    }
                    Surface s = surfaces[slot];
                    if (s == null || s.kind != kind) {
                        s = surfaces[slot] = new Surface(dp, kind, r);
                    }
                    canvas.clipPath(outline);
                    s.draw(canvas, raw, pad, rect, r, luminance);
                    surface = s;
                } catch (RuntimeException | LinkageError e) {
                    failed = true;
                    LiquidGlassModule.logErr("Kyant Backdrop unavailable", e);
                }
            }
            if (surface == null) canvas.clipPath(outline);
            int color;
            if (surface == null) color = night ? 0xd5303034 : 0xc8fafafa;
            else if (kind == BAR) color = night ? 0x66121212 : 0x66fafafa;
            else if (kind == PANEL) color = luminance > .5f ? 0x35ffffff : 0x38121212;
            else color = night ? 0x85121212 : 0x70fafafa;
            fill.setColor(color);
            canvas.drawRect(0, 0, w, h, fill);
            if (glow > .001f && light != null) {
                fill.setShader(new RadialGradient(light[0]-rect.left, light[1]-rect.top,
                        Math.min(Math.max(w,h), 72f * dp), 0x55ffffff, 0x00ffffff, Shader.TileMode.CLAMP));
                fill.setAlpha(Math.round(255 * glow));
                canvas.drawRect(0, 0, w, h, fill);
                fill.setShader(null);
            }
            if (!seamless) {
                rim.setShader(surface == null ? null : surface.highlight);
                rim.setColor(surface != null && surface.highlight != null ? 0x80ffffff : 0x36ffffff);
                if (kind == PANEL) canvas.clipRect(0, 0, w, r);
                canvas.drawPath(outline, rim);
            }
        } finally {
            canvas.restoreToCount(save);
        }
    }

    // Fade in only the outside shadow below the button's top edge. The status
    // strip ends at toolbar y=0, even while the pressed glass moves upwards.
    @androidx.annotation.RequiresApi(31)
    private void drawHeaderShadow(Canvas canvas, Path outline, RectF rect) {
        if (headerShadowMask == null) {
            headerShadowMask = new Paint();
            headerShadowMask.setBlendMode(BlendMode.DST_IN);
            headerShadowMask.setShader(new LinearGradient(0, 0, 0, 16f * dp,
                    Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP));
        }
        float top = Math.max(0f, -rect.top);
        float pad = 3f * shadow.getShadowLayerRadius() + Math.abs(shadow.getShadowLayerDy());
        float right = rect.width() + pad, bottom = rect.height() + pad;
        int layer = canvas.saveLayer(-pad, top, right, bottom, null);
        try {
            canvas.clipRect(-pad, top, right, bottom);
            canvas.drawPath(outline, shadow);
            canvas.translate(0, top);
            canvas.drawRect(-pad, 0, right, bottom - top, headerShadowMask);
        } finally {
            canvas.restoreToCount(layer);
        }
    }

    @TargetApi(31)
    private static final class Surface {
        final RenderNode layer = new RenderNode("Kyant Backdrop");
        final KyantLens lens;
        float radius;
        final int kind;
        Shader highlight;
        float lastLum = -1f;
        Surface(float dp, int kind, float radius) {
            this.kind = kind;
            this.radius = radius;
            lens = new KyantLens(dp, kind, radius);
        }

        void draw(Canvas canvas, RenderNode source, int pad, RectF rect, float r, float lum) {
            int w = (int) Math.ceil(rect.width()), h = (int) Math.ceil(rect.height());
            // Animated corners share one RenderNode and shader scope.
            boolean reshaped = (kind == BAR || kind == PANEL) && radius != r;
            if (reshaped) {
                radius = r;
                lens.updateRadius(r);
            }
            if (reshaped || layer.getWidth() != w || layer.getHeight() != h ||
                    (kind == PANEL && Math.abs(lastLum - lum) > .02f)) {
                layer.setPosition(0, 0, w, h);
                highlight = lens.configure(canvas, layer, w, h, lum);
                lastLum = lum;
            }
            RecordingCanvas rc = layer.beginRecording(w,h);
            try {
                rc.translate(-pad - rect.left, -pad - rect.top);
                rc.drawRenderNode(source);
            } finally {
                layer.endRecording();
            }
            canvas.drawRenderNode(layer);
        }
    }
}
