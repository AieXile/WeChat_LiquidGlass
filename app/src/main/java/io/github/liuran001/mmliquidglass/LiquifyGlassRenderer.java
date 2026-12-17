package io.github.liuran001.mmliquidglass;

import android.annotation.TargetApi;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RecordingCanvas;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;

/**
 * Renders adaptive iOS-style Liquid Glass controls, 3bdul7akim/liquify Metaball merges,
 * and flush Adaptive Luminance expanded panels with chromatic edge refraction and zero
 * outer drop-shadow muddiness.
 */
final class LiquifyGlassRenderer {
    private static final float LIGHT_ANGLE_COS = 0.70710678f;
    private static final float LIGHT_ANGLE_SIN = 0.70710678f;
    private static final int MAX_BUTTONS = 5;
    private static final int MAX_SLOTS = 2;

    private static final float BUTTON_SATURATION = 1.5f;
    private static final float BUTTON_BLUR_DP = 4.5f;
    private static final float BUTTON_REFRACTION_HEIGHT_DP = 14.0f;
    private static final float BUTTON_REFRACTION_AMOUNT_DP = 26.0f;
    private static final float BUTTON_DEPTH_EFFECT = 0.35f;
    private static final float BUTTON_DISPERSION = 0.24f;

    private static final String COMMON_PRELUDE =
            "uniform shader content;\n"
            + "uniform float2 offset;\n"
            + "uniform float aaInverse;\n"
            + "uniform float4 bounds;\n"
            + "uniform float refractionHeight;\n"
            + "uniform float depthEffect;\n"
            + "uniform float dispersion;\n"
            + "layout(color) uniform half4 tintColor;\n"
            + "layout(color) uniform half4 highlightColor;\n"
            + "uniform float highlightIntensity;\n"
            + "uniform float highlightWidth;\n"
            + "uniform float2 highlightNormal;\n"
            + "uniform float highlightAmbient;\n"
            + "layout(color) uniform half4 hairlineColor;\n"
            + "uniform float hairlineWidth;\n"
            + "layout(color) uniform half4 glowColor;\n"
            + "float radiusAt(float2 coord, float4 radii) {\n"
            + "    float2 pair = mix(radii.xw, radii.yz, step(0.0, coord.x));\n"
            + "    return mix(pair.y, pair.x, step(0.0, -coord.y));\n"
            + "}\n"
            + "float3 sdgElement(float2 coord, float4 rect, float4 radii) {\n"
            + "    float2 local = coord - rect.xy;\n"
            + "    float radius = radiusAt(local, radii);\n"
            + "    float2 cornerCoord = abs(local) - (rect.zw - float2(radius));\n"
            + "    float2 outside = max(cornerCoord, 0.0);\n"
            + "    float outsideSq = dot(outside, outside);\n"
            + "    float invLen = inversesqrt(max(outsideSq, 1e-12));\n"
            + "    float distance = outsideSq * invLen - radius + min(max(cornerCoord.x, cornerCoord.y), 0.0);\n"
            + "    float2 normal = outsideSq > 0.0\n"
            + "        ? outside * invLen\n"
            + "        : (cornerCoord.x > cornerCoord.y ? float2(1.0, 0.0) : float2(0.0, 1.0));\n"
            + "    float2 quadrant = float2(local.x < 0.0 ? -1.0 : 1.0, local.y < 0.0 ? -1.0 : 1.0);\n"
            + "    return float3(distance, normal * quadrant);\n"
            + "}\n"
            + "float blendWeight(float a, float b, float2 k) {\n"
            + "    if (k.x <= 0.0) return step(a, b);\n"
            + "    return clamp(0.5 + (b - a) * k.y, 0.0, 1.0);\n"
            + "}\n"
            + "float circleMap(float x) { return 1.0 - sqrt(max(0.0, 1.0 - x * x)); }\n"
            + "half touchLight(float2 coord, float4 light) {\n"
            + "    if (light.w <= 0.0 || light.z <= 0.0) return half(0.0);\n"
            + "    float d = distance(coord, light.xy);\n"
            + "    half spot = half(0.08 + 0.15 * (1.0 - smoothstep(light.z * 0.5, light.z, d)));\n"
            + "    return spot * half(light.w);\n"
            + "}\n"
            + "half4 dispersed(float2 refractedCoord, float2 dispersedCoord) {\n"
            + "    if (dot(dispersedCoord, dispersedCoord) < 0.01) {\n"
            + "        return content.eval(refractedCoord);\n"
            + "    }\n"
            + "    half4 color = half4(0.0);\n"
            + "    half4 red = content.eval(refractedCoord + dispersedCoord);\n"
            + "    color.r += red.r / 3.5; color.a += red.a / 7.0;\n"
            + "    half4 orange = content.eval(refractedCoord + dispersedCoord * (2.0 / 3.0));\n"
            + "    color.r += orange.r / 3.5; color.g += orange.g / 7.0; color.a += orange.a / 7.0;\n"
            + "    half4 yellow = content.eval(refractedCoord + dispersedCoord * (1.0 / 3.0));\n"
            + "    color.r += yellow.r / 3.5; color.g += yellow.g / 3.5; color.a += yellow.a / 7.0;\n"
            + "    half4 green = content.eval(refractedCoord);\n"
            + "    color.g += green.g / 3.5; color.a += green.a / 7.0;\n"
            + "    half4 cyan = content.eval(refractedCoord - dispersedCoord * (1.0 / 3.0));\n"
            + "    color.g += cyan.g / 3.5; color.b += cyan.b / 3.0; color.a += cyan.a / 7.0;\n"
            + "    half4 blue = content.eval(refractedCoord - dispersedCoord * (2.0 / 3.0));\n"
            + "    color.b += blue.b / 3.0; color.a += blue.a / 7.0;\n"
            + "    half4 purple = content.eval(refractedCoord - dispersedCoord);\n"
            + "    color.r += purple.r / 7.0; color.b += purple.b / 3.0; color.a += purple.a / 7.0;\n"
            + "    return color;\n"
            + "}\n";

    private static final String SHADE_TAIL =
            "    float mask = clamp(0.5 - sd * aaInverse, 0.0, 1.0);\n"
            + "    if (mask <= 0.0) return half4(0.0);\n"
            + "    float band = max(refractionHeight, max(highlightWidth, hairlineWidth));\n"
            + "    float2 grad = float2(0.0);\n"
            + "    float confidence = 0.0;\n"
            + "    float fieldSlope = 1.0;\n"
            + "    if (abs(sd) < band) {\n"
            + "        float slopeSq = dot(fieldGradient, fieldGradient);\n"
            + "        float invSlope = inversesqrt(max(slopeSq, 1e-8));\n"
            + "        fieldSlope = slopeSq * invSlope;\n"
            + "        if (fieldSlope > 0.0001) {\n"
            + "            grad = fieldGradient * invSlope;\n"
            + "            confidence = smoothstep(0.55, 0.97, fieldSlope);\n"
            + "        }\n"
            + "    }\n"
            + "    float2 sampleCoord = coord;\n"
            + "    float2 dispersedCoord = float2(0.0);\n"
            + "    float bandHeight = refraction.x;\n"
            + "    if (bandHeight > 0.0 && -sd < bandHeight && confidence > 0.0) {\n"
            + "        float2 bendDir = grad;\n"
            + "        if (depthEffect > 0.0) {\n"
            + "            float2 radial = p - nearestCenter;\n"
            + "            float radialSq = dot(radial, radial);\n"
            + "            if (radialSq > 1e-8) {\n"
            + "                bendDir = normalize(grad + depthEffect * (radial * inversesqrt(radialSq)));\n"
            + "            }\n"
            + "        }\n"
            + "        float bend = refraction.y * confidence;\n"
            + "        float t = 1.0 + min(sd, 0.0) / bandHeight;\n"
            + "        float d = circleMap(t) * bend;\n"
            + "        sampleCoord = coord + d * bendDir;\n"
            + "        if (dispersion > 0.0) {\n"
            + "            float2 fromCenter = p - nearestCenter;\n"
            + "            float halfArea = max(nearestHalfSize.x * nearestHalfSize.y, 1.0);\n"
            + "            dispersedCoord = d * bendDir * (dispersion * fromCenter.x * fromCenter.y / halfArea);\n"
            + "        }\n"
            + "    }\n"
            + "    half4 color = dispersion > 0.0 ? dispersed(sampleCoord, dispersedCoord) : content.eval(sampleCoord);\n"
            + "    color *= half(mask);\n"
            + "    if (tintColor.a > 0.0) {\n"
            + "        half4 tintPremul = half4(tintColor.rgb * tintColor.a, tintColor.a);\n"
            + "        color = tintPremul * half(mask) + color * (half(1.0) - tintColor.a);\n"
            + "    }\n"
            + "    color.rgb = clamp(color.rgb + lightMix * color.a, half3(0.0), half3(color.a));\n"
            + "    if (highlightWidth > 0.0 && highlightIntensity > 0.0) {\n"
            + "        float aligned = abs(dot(grad, highlightNormal));\n"
            + "        float directional = mix(aligned, 1.0, highlightAmbient) * confidence;\n"
            + "        float rim = (1.0 - smoothstep(0.0, highlightWidth, max(-sd, 0.0))) * step(sd, 0.5);\n"
            + "        half intensity = half(rim * directional * mask * highlightIntensity);\n"
            + "        color.rgb = mix(color.rgb, highlightColor.rgb * color.a, intensity);\n"
            + "        color.a = min(color.a + intensity, half(1.0));\n"
            + "    }\n"
            + "    if (hairlineWidth > 0.0 && hairlineColor.a > 0.0) {\n"
            + "        float lineDist = -sd / max(fieldSlope, 0.25);\n"
            + "        float line = (1.0 - smoothstep(hairlineWidth - 0.5, hairlineWidth + 0.5, lineDist)) * mask;\n"
            + "        line *= 0.66 + 0.34 * grad.y;\n"
            + "        half hAlpha = half(line) * hairlineColor.a;\n"
            + "        color = half4(hairlineColor.rgb * hAlpha, hAlpha) + color * (half(1.0) - hAlpha);\n"
            + "    }\n"
            + "    return color;\n"
            + "}\n";

    private static final String SINGLE_GLASS_SHADER = COMMON_PRELUDE
            + "uniform float4 rect0;\n"
            + "uniform float4 radii0;\n"
            + "uniform float4 param0;\n"
            + "uniform float4 light0;\n"
            + "half4 main(float2 coord) {\n"
            + "    float2 p = coord + offset;\n"
            + "    if (p.x < bounds.x || p.y < bounds.y || p.x > bounds.z || p.y > bounds.w) return half4(0.0);\n"
            + "    float3 f0 = sdgElement(p, rect0, radii0);\n"
            + "    float sd = f0.x;\n"
            + "    float2 fieldGradient = f0.yz;\n"
            + "    float2 nearestCenter = rect0.xy;\n"
            + "    float2 nearestHalfSize = rect0.zw;\n"
            + "    float2 refraction = param0.zw;\n"
            + "    half3 lightMix = glowColor.rgb * touchLight(p, light0);\n"
            + SHADE_TAIL;

    // Accumulate one distance field. The nearest control carries its interaction
    // radius, so pressing a middle button can connect both sides independently.
    private static final String GROUP_SHADER = COMMON_PRELUDE
            + "uniform float4 rects[5]; uniform float4 params[5]; uniform float4 lights[5];\n"
            + "uniform float count;\n"
            + "uniform float emojiJoin;\n"
            + "half4 main(float2 coord) {\n"
            + "    float2 p = coord + offset;\n"
            + "    if (p.x < bounds.x || p.y < bounds.y || p.x > bounds.z || p.y > bounds.w) return half4(0.0);\n"
            + "    float3 field = sdgElement(p, rects[0], float4(params[0].x));\n"
            + "    float4 nearest = rects[0];\n"
            + "    float reach = params[0].y;\n"
            + "    float2 refraction = params[0].zw;\n"
            + "    half spot = touchLight(p, lights[0]);\n"
            + "    for (int i = 1; i < 5; ++i) {\n"
            + "        if (float(i) < count) {\n"
            + "            float3 nextField = sdgElement(p, rects[i], float4(params[i].x));\n"
            + "            float k = max(reach, params[i].y);\n"
            + "            if (i == 1) k = max(k, emojiJoin);\n"
            + "            float t = blendWeight(field.x, nextField.x, float2(k, 0.5 / max(k, 0.001)));\n"
            + "            float take = step(nextField.x, field.x);\n"
            + "            nearest = mix(nearest, rects[i], take);\n"
            + "            reach = mix(reach, params[i].y, take);\n"
            + "            field = mix(nextField, field, t);\n"
            + "            field.x -= k * t * (1.0 - t);\n"
            + "            refraction = mix(params[i].zw, refraction, t);\n"
            + "            spot = max(spot, touchLight(p, lights[i]));\n"
            + "        }\n"
            + "    }\n"
            + "    float sd = field.x;\n"
            + "    float2 fieldGradient = field.yz;\n"
            + "    float2 nearestCenter = nearest.xy;\n"
            + "    float2 nearestHalfSize = nearest.zw;\n"
            // A soft vertical reflection follows each moving surface, including a multiline pill.
            + "    float v = clamp((p.y - nearest.y) / max(nearest.w, 1.0), -1.0, 1.0);\n"
            + "    half bevel = half(0.058 * smoothstep(0.52, 1.0, abs(v)) - 0.021 * (1.0 - abs(v)));\n"
            + "    half3 lightMix = glowColor.rgb * spot + half3(bevel);\n"
            + SHADE_TAIL;

    private final boolean shaderSupported;
    private final boolean blurSupported;
    private final RenderNode blurredBackdrop;
    private final RenderNode adaptiveBackdrop;
    private final RenderNode[] layers;
    private final RuntimeShader panelShader;
    private final RuntimeShader groupShader;
    private RenderEffect buttonFrostEffect;
    private float cachedButtonLuminance = -1.0f;
    private RenderEffect adaptiveEffect;
    private float cachedAdaptiveLuminance = -1.0f;

    private final Paint fallbackFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint topHighlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint topHairlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path fallbackPath = new Path();
    private final Path topHighlightPath = new Path();
    private final RectF unionBounds = new RectF();
    private final float[] cornerRadiiArray = new float[8];
    private boolean blurDirty = true;
    private boolean adaptiveDirty = true;

    LiquifyGlassRenderer(float density) {
        this.topHighlightPaint.setStyle(Paint.Style.STROKE);
        this.topHighlightPaint.setStrokeCap(Paint.Cap.ROUND);
        if (Build.VERSION.SDK_INT >= 29) {
            this.topHighlightPaint.setBlendMode(BlendMode.PLUS);
        }
        this.topHairlinePaint.setStyle(Paint.Style.STROKE);
        this.topHairlinePaint.setStrokeCap(Paint.Cap.ROUND);

        if (Build.VERSION.SDK_INT >= 31) {
            this.blurSupported = true;
            this.blurredBackdrop = new RenderNode("wxLiquifyBlur");
            this.adaptiveBackdrop = new RenderNode("wxAdaptiveLuminanceBlur");

            this.layers = new RenderNode[MAX_SLOTS];
            for (int i = 0; i < MAX_SLOTS; i++) {
                this.layers[i] = new RenderNode("wxLiquifyLayer" + i);
            }

            boolean agslOk = false;
            RuntimeShader panel = null;
            RuntimeShader group = null;
            if (Build.VERSION.SDK_INT >= 33) {
                try {
                    panel = new RuntimeShader(SINGLE_GLASS_SHADER);
                    group = new RuntimeShader(GROUP_SHADER);
                    agslOk = true;
                } catch (Throwable th) {
                    LiquidGlassModule.logErr("liquify AGSL shader rejected", th);
                    panel = null;
                    group = null;
                }
            }
            this.shaderSupported = agslOk;
            this.panelShader = panel;
            this.groupShader = group;
        } else {
            this.blurSupported = false;
            this.shaderSupported = false;
            this.blurredBackdrop = null;
            this.adaptiveBackdrop = null;
            this.layers = null;
            this.panelShader = null;
            this.groupShader = null;
        }
    }

    void markBackdropDirty() {
        this.blurDirty = true;
        this.adaptiveDirty = true;
    }

    @TargetApi(31)
    private void ensureButtonBackdrop(RenderNode rawBackdrop, float rowLuminance, float density) {
        if (!this.blurSupported || rawBackdrop == null || this.blurredBackdrop == null) return;
        int w = rawBackdrop.getWidth();
        int h = rawBackdrop.getHeight();
        if (w <= 0 || h <= 0) return;

        float lum = clamp(rowLuminance, 0.0f, 1.0f);
        boolean lumChanged = Math.abs(lum - this.cachedButtonLuminance) > 0.01f || this.buttonFrostEffect == null;
        if (lumChanged) {
            this.cachedButtonLuminance = lum;
            // Automatically lift brightness on dark/black backdrops so glass never turns muddy black.
            float darkWeight = clamp((0.55f - lum) / 0.55f, 0.0f, 1.0f);
            float brightness = lerp(0.05f, 0.08f, darkWeight);
            float contrast = lerp(0.94f, 0.92f, darkWeight);
            ColorMatrix cm = buildColorControlsMatrix(brightness, contrast, BUTTON_SATURATION);
            RenderEffect colorFx = RenderEffect.createColorFilterEffect(new ColorMatrixColorFilter(cm));
            float blurPx = BUTTON_BLUR_DP * density;
            this.buttonFrostEffect = RenderEffect.createBlurEffect(blurPx, blurPx, colorFx, Shader.TileMode.CLAMP);
        }

        if (this.blurDirty || this.blurredBackdrop.getWidth() != w || this.blurredBackdrop.getHeight() != h) {
            this.blurredBackdrop.setPosition(0, 0, w, h);
            RecordingCanvas rc = this.blurredBackdrop.beginRecording(w, h);
            try {
                rc.drawRenderNode(rawBackdrop);
            } finally {
                this.blurredBackdrop.endRecording();
            }
            this.blurDirty = false;
        }
        this.blurredBackdrop.setRenderEffect(this.buttonFrostEffect);
    }

    @TargetApi(31)
    private void ensureAdaptiveBackdrop(RenderNode rawBackdrop, float averageLuminance, float density) {
        if (!this.blurSupported || rawBackdrop == null || this.adaptiveBackdrop == null) return;
        int w = rawBackdrop.getWidth();
        int h = rawBackdrop.getHeight();
        if (w <= 0 || h <= 0) return;

        float lum = clamp(averageLuminance, 0.0f, 1.0f);
        boolean lumChanged = Math.abs(lum - this.cachedAdaptiveLuminance) > 0.01f || this.adaptiveEffect == null;
        if (lumChanged) {
            this.cachedAdaptiveLuminance = lum;
            // Automatically brighten on dark/black wallpapers instead of darkening further.
            float darkWeight = clamp((0.55f - lum) / 0.55f, 0.0f, 1.0f);
            float brightness = lerp(0.06f, 0.045f, darkWeight);
            float contrast = lerp(0.88f, 0.95f, darkWeight);
            float blurDp = lerp(12.0f, 16.0f, darkWeight);

            ColorMatrix cm = buildColorControlsMatrix(brightness, contrast, 1.5f);
            RenderEffect colorFx = RenderEffect.createColorFilterEffect(new ColorMatrixColorFilter(cm));
            float blurPx = blurDp * density;
            this.adaptiveEffect = RenderEffect.createBlurEffect(blurPx, blurPx, colorFx, Shader.TileMode.CLAMP);
        }

        if (this.adaptiveDirty || this.adaptiveBackdrop.getWidth() != w || this.adaptiveBackdrop.getHeight() != h) {
            this.adaptiveBackdrop.setPosition(0, 0, w, h);
            RecordingCanvas rc = this.adaptiveBackdrop.beginRecording(w, h);
            try {
                rc.drawRenderNode(rawBackdrop);
            } finally {
                this.adaptiveBackdrop.endRecording();
            }
            this.adaptiveDirty = false;
        }
        this.adaptiveBackdrop.setRenderEffect(this.adaptiveEffect);
    }

    private static ColorMatrix buildColorControlsMatrix(float brightness, float contrast, float saturation) {
        float invSat = 1.0f - saturation;
        float r = 0.213f * invSat;
        float g = 0.715f * invSat;
        float b = 0.072f * invSat;
        float t = (0.5f - contrast * 0.5f + brightness) * 255.0f;
        float cr = contrast * r;
        float cg = contrast * g;
        float cb = contrast * b;
        float cs = contrast * saturation;
        return new ColorMatrix(new float[]{
                cr + cs, cg, cb, 0.0f, t,
                cr, cg + cs, cb, 0.0f, t,
                cr, cg, cb + cs, 0.0f, t,
                0.0f, 0.0f, 0.0f, 1.0f, 0.0f
        });
    }

    private static int adaptiveFrostTint(float lum, float lightAlpha, float darkAlpha) {
        float darkWeight = clamp((0.55f - lum) / 0.55f, 0.0f, 1.0f);
        int a = Math.round(lerp(lightAlpha, darkAlpha, darkWeight) * 255.0f);
        return (a << 24) | 0x00FFFFFF;
    }

    private static int adaptiveRimHairlineColor(float lum) {
        // Cool muted dark-slate bevel on light backgrounds; subtle soft dark rim on dark backgrounds.
        float lightWeight = clamp((lum - 0.30f) / 0.45f, 0.0f, 1.0f);
        int a = Math.round(lerp(0.08f, 0.16f, lightWeight) * 255.0f);
        return (a << 24) | 0x00141820;
    }

    private final float[] rects = new float[MAX_BUTTONS * 4];
    private final float[] params = new float[MAX_BUTTONS * 4];
    private final float[] lights = new float[MAX_BUTTONS * 4];
    private final RectF fallbackRect = new RectF();
    private int count;
    private float emojiJoin;

    void beginButtons(float emojiJoin) {
        // The transition joins only slots 0 and 1. Drag reach still propagates
        // to every neighbour, including the add button.
        this.emojiJoin = emojiJoin;
        count = 0;
        unionBounds.setEmpty();
    }

    void addButton(RectF rect, float radius, float[] light, float glow, float reach, float density) {
        if (rect.isEmpty() || count == MAX_BUTTONS) return;
        int i = count++ * 4;
        unionBounds.union(rect);
        float side = Math.min(rect.width(), rect.height());
        rects[i] = rect.centerX();
        rects[i + 1] = rect.centerY();
        rects[i + 2] = rect.width() * .5f;
        rects[i + 3] = rect.height() * .5f;
        params[i] = Math.min(radius, side * .5f);
        params[i + 1] = reach;
        params[i + 2] = Math.min(BUTTON_REFRACTION_HEIGHT_DP * density, side * .45f);
        params[i + 3] = -Math.min(BUTTON_REFRACTION_AMOUNT_DP * density, side * .62f);
        lights[i] = light[0];
        lights[i + 1] = light[1];
        lights[i + 2] = side * 1.5f;
        lights[i + 3] = glow;
    }

    void drawButtons(Canvas canvas, RenderNode rawBackdrop, int backdropPad, float rowLuminance, float density, boolean night) {
        if (count == 0) return;
        if (shaderSupported && rawBackdrop != null && canvas.isHardwareAccelerated() && Build.VERSION.SDK_INT >= 33) {
            try {
                ensureButtonBackdrop(rawBackdrop, rowLuminance, density);
                int totalW = blurredBackdrop.getWidth();
                int totalH = Math.min(blurredBackdrop.getHeight(),
                        (int) Math.ceil(unionBounds.bottom + backdropPad + 16f * density));
                if (totalW > 0 && totalH > 0) {
                    unionBounds.inset(-12f * density, -12f * density);
                    RuntimeShader shader = groupShader;
                    shader.setFloatUniform("offset", -backdropPad, -backdropPad);
                    shader.setFloatUniform("aaInverse", .9f);
                    shader.setFloatUniform("bounds", unionBounds.left, unionBounds.top,
                            unionBounds.right, unionBounds.bottom);
                    shader.setFloatUniform("refractionHeight", BUTTON_REFRACTION_HEIGHT_DP * density);
                    shader.setFloatUniform("depthEffect", BUTTON_DEPTH_EFFECT);
                    shader.setFloatUniform("dispersion", BUTTON_DISPERSION);
                    shader.setFloatUniform("count", (float) count);
                    shader.setFloatUniform("emojiJoin", emojiJoin);
                    shader.setFloatUniform("rects", rects);
                    shader.setFloatUniform("params", params);
                    shader.setFloatUniform("lights", lights);

                    boolean lightBg = !night && rowLuminance > .42f;
                    shader.setColorUniform("glowColor", Color.WHITE);
                    shader.setColorUniform("tintColor", lightBg ? 0x52ffffff : (rowLuminance > .42f ? 0xb8232328 : 0x752e2e33));
                    shader.setColorUniform("highlightColor", Color.WHITE);
                    shader.setFloatUniform("highlightIntensity", lightBg ? 0.91f : 0.34f);
                    shader.setFloatUniform("highlightWidth", Math.max(1.5f, 2.1f * density));
                    shader.setFloatUniform("highlightNormal", LIGHT_ANGLE_COS, LIGHT_ANGLE_SIN);
                    shader.setFloatUniform("highlightAmbient", 0.48f);
                    shader.setColorUniform("hairlineColor", lightBg ? 0x52141820 : 0x4cFFFFFF);
                    shader.setFloatUniform("hairlineWidth", Math.max(1.0f, 0.55f * density));

                    RenderNode layer = layers[0];
                    layer.setPosition(0, 0, totalW, totalH);
                    RecordingCanvas rc = layer.beginRecording(totalW, totalH);
                    try {
                        rc.drawRenderNode(this.blurredBackdrop);
                    } finally {
                        layer.endRecording();
                    }
                    layer.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"));
                    layer.setAlpha(1f);

                    int save = canvas.save();
                    canvas.translate(-backdropPad, -backdropPad);
                    canvas.drawRenderNode(layer);
                    canvas.restoreToCount(save);
                    return;
                }
            } catch (Throwable th) {
                LiquidGlassModule.logErr("liquify button group failed", th);
            }
        }

        for (int i = 0; i < count * 4; i += 4) {
            fallbackRect.set(rects[i] - rects[i + 2], rects[i + 1] - rects[i + 3],
                    rects[i] + rects[i + 2], rects[i + 1] + rects[i + 3]);
            drawFallbackGlass(canvas, fallbackRect, params[i], night ? 0f : rowLuminance, 1f, 0);
        }
    }

    /**
     * Draws the expanded '+' / emoji panel using Adaptive Luminance Glass (automatically
     * brightening on dark backdrops) with flush left/right/bottom geometry, top-left &
     * top-right rounded corners, and top-only adaptive edge rim.
     */
    void drawAdaptivePanel(Canvas canvas, int slot, RenderNode rawBackdrop, int backdropPad,
                           RectF panelRect, float topCornerRadius, float averageLuminance,
                           float density, boolean dark) {
        if (panelRect.width() <= 0.0f || panelRect.height() <= 0.0f) return;
        float r = Math.min(topCornerRadius, Math.min(panelRect.width() * 0.5f, panelRect.height()));

        this.cornerRadiiArray[0] = r;
        this.cornerRadiiArray[1] = r;
        this.cornerRadiiArray[2] = r;
        this.cornerRadiiArray[3] = r;
        this.cornerRadiiArray[4] = 0.0f;
        this.cornerRadiiArray[5] = 0.0f;
        this.cornerRadiiArray[6] = 0.0f;
        this.cornerRadiiArray[7] = 0.0f;
        this.fallbackPath.rewind();
        this.fallbackPath.addRoundRect(panelRect, this.cornerRadiiArray, Path.Direction.CW);

        boolean rendered = false;
        if (this.shaderSupported && rawBackdrop != null && canvas.isHardwareAccelerated()
                && slot >= 0 && slot < MAX_SLOTS && Build.VERSION.SDK_INT >= 33) {
            try {
                ensureAdaptiveBackdrop(rawBackdrop, averageLuminance, density);
                int totalW = this.adaptiveBackdrop.getWidth();
                int totalH = this.adaptiveBackdrop.getHeight();
                if (totalW > 0 && totalH > 0) {
                    RuntimeShader shader = panelShader;
                    float minSide = Math.min(panelRect.width(), panelRect.height());
                    float band = Math.min(24.0f * density, minSide * 0.45f);
                    float bend = -minSide * 0.5f;

                    shader.setFloatUniform("offset", -backdropPad, -backdropPad);
                    shader.setFloatUniform("aaInverse", 0.9f);
                    shader.setFloatUniform("bounds", panelRect.left - 2.0f, panelRect.top - 2.0f,
                            panelRect.right + 2.0f, panelRect.bottom + 2.0f);
                    shader.setFloatUniform("refractionHeight", band);
                    shader.setFloatUniform("depthEffect", 1.0f);
                    shader.setFloatUniform("dispersion", 0.0f);
                    shader.setFloatUniform("rect0", panelRect.centerX(), panelRect.centerY(),
                            panelRect.width() * 0.5f, panelRect.height() * 0.5f);
                    shader.setFloatUniform("radii0", r, r, 0.0f, 0.0f);
                    shader.setFloatUniform("param0", 0.0f, 1.0f, band, bend);
                    shader.setFloatUniform("light0", 0.0f, 0.0f, 0.0f, 0.0f);
                    shader.setColorUniform("glowColor", Color.WHITE);

                    shader.setColorUniform("tintColor", adaptiveFrostTint(averageLuminance, 0.32f, 0.025f));
                    shader.setColorUniform("highlightColor", Color.WHITE);
                    // Disable 4-sided highlight/hairline inside shader; draw top-only bevel below.
                    shader.setFloatUniform("highlightIntensity", 0.0f);
                    shader.setFloatUniform("highlightWidth", 0.0f);
                    shader.setFloatUniform("highlightNormal", LIGHT_ANGLE_COS, LIGHT_ANGLE_SIN);
                    shader.setFloatUniform("highlightAmbient", 0.0f);
                    shader.setColorUniform("hairlineColor", Color.TRANSPARENT);
                    shader.setFloatUniform("hairlineWidth", 0.0f);

                    RenderNode layer = this.layers[slot];
                    layer.setPosition(0, 0, totalW, totalH);
                    RecordingCanvas rc = layer.beginRecording(totalW, totalH);
                    try {
                        rc.drawRenderNode(this.adaptiveBackdrop);
                    } finally {
                        layer.endRecording();
                    }
                    layer.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"));
                    layer.setAlpha(1.0f);

                    int save = canvas.save();
                    canvas.translate(-backdropPad, -backdropPad);
                    canvas.drawRenderNode(layer);
                    canvas.restoreToCount(save);
                    rendered = true;
                }
            } catch (Throwable th) {
                LiquidGlassModule.logErr("adaptive panel draw failed", th);
            }
        }

        if (!rendered) {
            this.fallbackFill.setStyle(Paint.Style.FILL);
            this.fallbackFill.setColor(averageLuminance > 0.45f ? 0xE6FFFFFF : 0xF02A2A2C);
            canvas.drawPath(this.fallbackPath, this.fallbackFill);
        }

        // Top-only rim (top edge & top-left/top-right rounded corners ONLY; no left/right/bottom highlight).
        this.topHighlightPath.rewind();
        this.topHighlightPath.moveTo(panelRect.left, panelRect.top + r);
        this.topHighlightPath.arcTo(panelRect.left, panelRect.top,
                panelRect.left + r * 2.0f, panelRect.top + r * 2.0f, 180.0f, 90.0f, false);
        this.topHighlightPath.lineTo(panelRect.right - r, panelRect.top);
        this.topHighlightPath.arcTo(panelRect.right - r * 2.0f, panelRect.top,
                panelRect.right, panelRect.top + r * 2.0f, 270.0f, 90.0f, false);

        int save = canvas.save();
        canvas.clipPath(this.fallbackPath);

        int sheenTop = averageLuminance > 0.45f ? 0x48FFFFFF : 0x66FFFFFF;
        int sheenMid = averageLuminance > 0.45f ? 0x24FFFFFF : 0x33FFFFFF;
        this.topHighlightPaint.setStrokeWidth(Math.max(1.2f, 0.75f * density * 2.0f));
        this.topHighlightPaint.setShader(new LinearGradient(
                panelRect.left, panelRect.top,
                panelRect.left, panelRect.top + r,
                new int[]{sheenTop, sheenMid, 0x00FFFFFF},
                new float[]{0.0f, 0.35f, 1.0f},
                Shader.TileMode.CLAMP));
        canvas.drawPath(this.topHighlightPath, this.topHighlightPaint);
        this.topHighlightPaint.setShader(null);

        int rimHair = adaptiveRimHairlineColor(averageLuminance);
        this.topHairlinePaint.setStrokeWidth(Math.max(1.0f, 0.85f * density * 2.0f));
        this.topHairlinePaint.setShader(new LinearGradient(
                panelRect.left, panelRect.top,
                panelRect.left, panelRect.top + r,
                new int[]{rimHair, rimHair, 0x00141820},
                new float[]{0.0f, 0.35f, 1.0f},
                Shader.TileMode.CLAMP));
        canvas.drawPath(this.topHighlightPath, this.topHairlinePaint);
        this.topHairlinePaint.setShader(null);

        canvas.restoreToCount(save);
    }

    private void drawFallbackGlass(Canvas canvas, RectF rect, float r, float lum, float alpha, int customTint) {
        this.fallbackFill.setStyle(Paint.Style.FILL);
        int baseTint = customTint != 0 ? customTint : (lum > 0.45f ? 0xD8FFFFFF : 0xE63B3B3D);
        int a = Math.round(((baseTint >>> 24) & 0xFF) * alpha);
        this.fallbackFill.setColor((a << 24) | (baseTint & 0x00FFFFFF));
        canvas.drawRoundRect(rect, r, r, this.fallbackFill);
        this.fallbackFill.setStyle(Paint.Style.STROKE);
        this.fallbackFill.setColor(lum > 0.45f ? 0x30141820 : 0x4DFFFFFF);
        this.fallbackFill.setAlpha(Math.round(this.fallbackFill.getAlpha() * alpha));
        this.fallbackFill.setStrokeWidth(1f);
        canvas.drawRoundRect(rect, r, r, this.fallbackFill);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float clamp(float v, float min, float max) {
        return v < min ? min : (v > max ? max : v);
    }
}
