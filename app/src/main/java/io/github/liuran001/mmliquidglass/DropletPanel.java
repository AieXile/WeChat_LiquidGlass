package io.github.liuran001.mmliquidglass;

import android.annotation.TargetApi;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RecordingCanvas;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.lang.ref.WeakReference;

/* JADX INFO: loaded from: classes.dex */
// Created only by the API 31+ renderer path in LiquidGlassInstaller.
@TargetApi(31)
final class DropletPanel extends View {
    private static final float ABERRATION = 1.0f;
    private static final float AMOUNT_DP = 14.0f;
    private static final String INNER_SHADOW_SHADER = "uniform float2 size;\nuniform float radius;\nuniform float blur;\nuniform float alpha;\nfloat radiusAt(float2 coord, float4 radii) {\n    if (coord.x >= 0.0) {\n        if (coord.y <= 0.0) return radii.y; else return radii.z;\n    } else {\n        if (coord.y <= 0.0) return radii.x; else return radii.w;\n    }\n}\nfloat sdRoundedRect(float2 coord, float2 halfSize, float radius) {\n    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));\n    float outside = length(max(cornerCoord, 0.0)) - radius;\n    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);\n    return outside + inside;\n}\nfloat2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {\n    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));\n    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {\n        return sign(coord) * normalize(max(cornerCoord, 0.0));\n    } else {\n        float gradX = step(cornerCoord.y, cornerCoord.x);\n        return sign(coord) * float2(gradX, 1.0 - gradX);\n    }\n}\nhalf4 main(float2 coord) {\n    float2 halfSize = size * 0.5;\n    float sd = sdRoundedRect(coord - halfSize, halfSize, radius);\n    float t = 1.0 - smoothstep(0.0, blur, -sd);\n    half a = half(alpha * t * t);\n    return half4(0.0, 0.0, 0.0, a);\n}\n";
    private static final String LENS_SHADER = "uniform shader content;\nuniform float2 size;\nuniform float2 offset;\nuniform float4 cornerRadii;\nuniform float refractionHeight;\nuniform float refractionAmount;\nuniform float depthEffect;\nuniform float chromaticAberration;\nfloat radiusAt(float2 coord, float4 radii) {\n    if (coord.x >= 0.0) {\n        if (coord.y <= 0.0) return radii.y; else return radii.z;\n    } else {\n        if (coord.y <= 0.0) return radii.x; else return radii.w;\n    }\n}\nfloat sdRoundedRect(float2 coord, float2 halfSize, float radius) {\n    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));\n    float outside = length(max(cornerCoord, 0.0)) - radius;\n    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);\n    return outside + inside;\n}\nfloat2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {\n    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));\n    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {\n        return sign(coord) * normalize(max(cornerCoord, 0.0));\n    } else {\n        float gradX = step(cornerCoord.y, cornerCoord.x);\n        return sign(coord) * float2(gradX, 1.0 - gradX);\n    }\n}\nfloat circleMap(float x) { return 1.0 - sqrt(1.0 - x * x); }\nhalf4 main(float2 coord) {\n    float2 halfSize = size * 0.5;\n    float2 centeredCoord = (coord + offset) - halfSize;\n    float radius = radiusAt(centeredCoord, cornerRadii);\n    float sd = sdRoundedRect(centeredCoord, halfSize, radius);\n    if (-sd >= refractionHeight) { return content.eval(coord); }\n    sd = min(sd, 0.0);\n    float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;\n    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));\n    float2 grad = normalize(gradSdRoundedRect(centeredCoord, halfSize,            gradRadius) + depthEffect * normalize(centeredCoord));\n    float2 refractedCoord = coord + d * grad;\n    if (chromaticAberration == 0.0) { return content.eval(refractedCoord); }\n    float dispersionIntensity = chromaticAberration            * ((centeredCoord.x * centeredCoord.y) / (halfSize.x * halfSize.y));\n    float2 dispersedCoord = d * grad * dispersionIntensity;\n    half4 color = half4(0.0);\n    half4 red = content.eval(refractedCoord + dispersedCoord);\n    color.r += red.r / 3.5; color.a += red.a / 7.0;\n    half4 orange = content.eval(refractedCoord + dispersedCoord * (2.0 / 3.0));\n    color.r += orange.r / 3.5; color.g += orange.g / 7.0; color.a += orange.a / 7.0;\n    half4 yellow = content.eval(refractedCoord + dispersedCoord * (1.0 / 3.0));\n    color.r += yellow.r / 3.5; color.g += yellow.g / 3.5; color.a += yellow.a / 7.0;\n    half4 green = content.eval(refractedCoord);\n    color.g += green.g / 3.5; color.a += green.a / 7.0;\n    half4 cyan = content.eval(refractedCoord - dispersedCoord * (1.0 / 3.0));\n    color.g += cyan.g / 3.5; color.b += cyan.b / 3.0; color.a += cyan.a / 7.0;\n    half4 blue = content.eval(refractedCoord - dispersedCoord * (2.0 / 3.0));\n    color.b += blue.b / 3.0; color.a += blue.a / 7.0;\n    half4 purple = content.eval(refractedCoord - dispersedCoord);\n    color.r += purple.r / 7.0; color.b += purple.b / 3.0; color.a += purple.a / 7.0;\n    return color;\n}\n";
    static final float PREVIEW_THRESHOLD = 0.001f;
    private static final float REFRACTION_DP = 10.0f;
    private static final float TAB_BACKDROP_REFRACTION_DP = 24.0f;
    private static final float TAB_ZOOM = 0.2f;
    private static final float WECHAT_ABERRATION = 0.45f;
    static final int WECHAT_ACCENT = -16268960;
    private int mAccentCache;
    private final RenderEffect mBackdropEffect;
    private final RenderNode mBackdropNode;
    private final Path mClip;
    private final float mDensity;
    private final Paint mFallbackFill;
    private RuntimeShader mInnerShader;
    private final Paint mInnerShadow;
    private RuntimeShader mLens;
    private boolean mNight;
    private final RenderNode mNode;
    private final int mPad;
    private final RenderNode mPageNode;
    private final WeakReference<ViewGroup> mPagerRef;
    private final Paint mPillSurface;
    private final Paint mPressTint;
    private float mProgress;
    private final GlassMaterial.Rim mRim;
    private final int[] mSelf;
    private final Paint mShadow;
    private final int[] mSrc;
    private final Path mTabBackdropClip;
    private RuntimeShader mTabBackdropLens;
    private WeakReference<ViewGroup> mTabRowRef;
    private final Paint mWash;

    static float previewTabScale(float f) {
        return (f * TAB_ZOOM) + ABERRATION;
    }

    int accentColour(ViewGroup viewGroup) {
        int iFirstLabelColour;
        if (LiquidGlassModule.app() == HostApp.WECHAT) {
            return WECHAT_ACCENT;
        }
        View viewTabAt = TabBarBridge.tabAt(viewGroup, TabBarBridge.selectedIndex(viewGroup));
        if (viewTabAt != null && (iFirstLabelColour = firstLabelColour(viewTabAt, 0)) != 0 && !isNeutral(iFirstLabelColour)) {
            this.mAccentCache = iFirstLabelColour;
        }
        int i = this.mAccentCache;
        if (i != 0) {
            return i;
        }
        return -16737793;
    }

    private static boolean isNeutral(int i) {
        int i2 = (i >> 16) & 255;
        int i3 = (i >> 8) & 255;
        int i4 = i & 255;
        return Math.max(i2, Math.max(i3, i4)) - Math.min(i2, Math.min(i3, i4)) < 24;
    }

    private int firstLabelColour(View view, int i) {
        if (i <= 4 && view.getVisibility() == View.VISIBLE) {
            if (view instanceof TextView) {
                TextView textView = (TextView) view;
                if (textView.getBackground() != null || textView.getText() == null || textView.getText().length() <= 0) {
                    return 0;
                }
                return textView.getCurrentTextColor() | (-16777216);
            }
            if (view instanceof ViewGroup) {
                ViewGroup viewGroup = (ViewGroup) view;
                for (int i2 = 0; i2 < viewGroup.getChildCount(); i2++) {
                    int iFirstLabelColour = firstLabelColour(viewGroup.getChildAt(i2), i + 1);
                    if (iFirstLabelColour != 0) {
                        return iFirstLabelColour;
                    }
                }
            }
        }
        return 0;
    }

    private static boolean isBadge(View view) {
        CharSequence text;
        String simpleName = view.getClass().getSimpleName();
        if (simpleName.contains("Badge") || simpleName.contains("RedDot")) {
            return true;
        }
        if (!(view instanceof TextView) || view.getBackground() == null || (text = ((TextView) view).getText()) == null) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char cCharAt = text.charAt(i);
            if (!Character.isDigit(cCharAt) && cCharAt != '+' && cCharAt != 8230) {
                return false;
            }
        }
        return true;
    }

    static void rowBadgePath(ViewGroup viewGroup, float f, float f2, Path path) {
        path.rewind();
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View childAt = viewGroup.getChildAt(i);
            if ((childAt instanceof ViewGroup) && childAt.getVisibility() == View.VISIBLE) {
                collectBadges((ViewGroup) childAt, (childAt.getX() + f) - viewGroup.getScrollX(), (childAt.getY() + f2) - viewGroup.getScrollY(), 0, path);
            }
        }
    }

    private static void collectBadges(ViewGroup viewGroup, float f, float f2, int i, Path path) {
        if (i > 8) {
            return;
        }
        for (int i2 = 0; i2 < viewGroup.getChildCount(); i2++) {
            View childAt = viewGroup.getChildAt(i2);
            if (childAt.getVisibility() == View.VISIBLE && childAt.getWidth() > 0 && childAt.getHeight() > 0) {
                float x = (childAt.getX() + f) - viewGroup.getScrollX();
                float y = (f2 + childAt.getY()) - viewGroup.getScrollY();
                if (isBadge(childAt)) {
                    float fMin = Math.min(childAt.getWidth(), childAt.getHeight()) * 0.5f;
                    path.addRoundRect(x, y, x + childAt.getWidth(), y + childAt.getHeight(), fMin, fMin, Path.Direction.CW);
                } else if (childAt instanceof ViewGroup) {
                    collectBadges((ViewGroup) childAt, x, y, i + 1, path);
                }
            }
        }
    }

    DropletPanel(Context context, ViewGroup viewGroup, ViewGroup viewGroup2, float f, boolean z) {
        super(context);
        this.mNode = new RenderNode("wxDroplet");
        this.mPageNode = new RenderNode("wxDropletPage");
        this.mBackdropNode = new RenderNode("wxDropletBackdrop");
        this.mWash = new Paint(1);
        this.mPressTint = new Paint(1);
        Paint paint = new Paint(1);
        this.mShadow = paint;
        this.mInnerShadow = new Paint(1);
        this.mClip = new Path();
        this.mPillSurface = new Paint(1);
        this.mFallbackFill = new Paint(1);
        this.mTabBackdropClip = new Path();
        this.mSelf = new int[2];
        this.mSrc = new int[2];
        this.mPagerRef = new WeakReference<>(viewGroup);
        this.mTabRowRef = new WeakReference<>(viewGroup2);
        this.mDensity = f;
        this.mPad = Math.round(60.0f * f);
        this.mRim = new GlassMaterial.Rim(f);
        paint.setColor(-16777216);
        this.mBackdropEffect = GlassMaterial.frost(f);
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                this.mLens = new RuntimeShader(LENS_SHADER);
                this.mTabBackdropLens = new RuntimeShader(LENS_SHADER);
                this.mInnerShader = new RuntimeShader(INNER_SHADOW_SHADER);
            } catch (Throwable th) {
                this.mLens = null;
                LiquidGlassModule.logErr("droplet shader rejected", th);
            }
        }
        setTheme(z);
        this.mPressTint.setColor(134217728);
        setWillNotDraw(false);
    }

    void setTheme(boolean z) {
        this.mNight = z;
        this.mPillSurface.setColor(GlassMaterial.surfaceColor(z));
        this.mWash.setColor(z ? 0x1affffff : 0x1a000000);
        invalidate();
    }

    void setTabRow(ViewGroup viewGroup) {
        this.mTabRowRef = new WeakReference<>(viewGroup);
        invalidate();
    }

    void setProgress(float f) {
        if (this.mProgress != f) {
            this.mProgress = f;
            invalidate();
        }
    }

    void refresh() {
        if (this.mProgress > PREVIEW_THRESHOLD) {
            invalidate();
        }
    }

    @Override // android.view.View
    protected void onSizeChanged(int i, int i2, int i3, int i4) {
        super.onSizeChanged(i, i2, i3, i4);
        this.mClip.reset();
        float fMin = Math.min(i, i2) * 0.5f;
        this.mClip.addRoundRect(0.0f, 0.0f, i, i2, fMin, fMin, Path.Direction.CW);
    }

    @Override // android.view.View
    protected void onDraw(Canvas canvas) {
        boolean zDrawLens;
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        float fMin = Math.min(width, height) * 0.5f;
        float fMax = Math.max(0.0f, Math.min(ABERRATION, this.mProgress));
        if (fMax > PREVIEW_THRESHOLD) {
            drawPressedShadow(canvas, width, height, fMin, fMax);
        }
        if (Build.VERSION.SDK_INT < 33 || this.mLens == null || fMax <= PREVIEW_THRESHOLD || !canvas.isHardwareAccelerated()) {
            zDrawLens = false;
        } else {
            try {
                zDrawLens = drawLens(canvas, width, height, fMin, fMax);
            } catch (Throwable th) {
                this.mLens = null;
                LiquidGlassModule.logErr("droplet lens failed", th);
                zDrawLens = false;
            }
        }
        if (!zDrawLens) {
            if (fMax > PREVIEW_THRESHOLD) {
                drawFallbackBackdrop(canvas, width, height, fMin);
            }
            drawSurfaceTints(canvas, 0.0f, 0.0f, width, height, fMin, fMax);
            if (fMax > PREVIEW_THRESHOLD) {
                int iSave = canvas.save();
                canvas.clipPath(this.mClip);
                drawTabMirror(canvas, 0.0f);
                canvas.restoreToCount(iSave);
            }
        }
        if (fMax > 0.0f) {
            float f = this.mDensity * 8.0f * fMax;
            if (Build.VERSION.SDK_INT >= 33 && f > 0.5f && this.mInnerShader != null && canvas.isHardwareAccelerated()) {
                float f2 = width;
                float f3 = height;
                this.mInnerShader.setFloatUniform("size", f2, f3);
                this.mInnerShader.setFloatUniform("radius", fMin);
                this.mInnerShader.setFloatUniform("blur", f);
                this.mInnerShader.setFloatUniform("alpha", 0.15f * fMax);
                this.mInnerShadow.setShader(this.mInnerShader);
                this.mInnerShadow.setAlpha(255);
                canvas.drawRoundRect(0.0f, 0.0f, f2, f3, fMin, fMin, this.mInnerShadow);
            }
            this.mRim.draw(canvas, width, height, fMin, fMax * 0.5f);
        }
    }

    private void drawPressedShadow(Canvas canvas, int i, int i2, float f, float f2) {
        int iRound = Math.round((this.mNight ? 38.0f : 26.0f) * f2);
        Paint paint = this.mShadow;
        float f3 = this.mDensity;
        paint.setShadowLayer(12.0f * f3, 0.0f, f3 * 2.0f, iRound << 24);
        int iSave = canvas.save();
        canvas.clipOutPath(this.mClip);
        canvas.drawRoundRect(0.0f, 0.0f, i, i2, f, f, this.mShadow);
        canvas.restoreToCount(iSave);
    }

    private void drawSurfaceTints(Canvas canvas, float f, float f2, float f3, float f4, float f5, float f6) {
        int iRound = Math.round((ABERRATION - f6) * 26.0f);
        if (iRound > 0) {
            this.mWash.setAlpha(iRound);
            canvas.drawRoundRect(f, f2, f3, f4, f5, f5, this.mWash);
        }
        int iRound2 = Math.round(8.0f * f6);
        if (iRound2 > 0) {
            this.mPressTint.setAlpha(iRound2);
            canvas.drawRoundRect(f, f2, f3, f4, f5, f5, this.mPressTint);
        }
    }

    private void drawTabMirror(Canvas canvas, float f) {
        if (getParent() instanceof LiquidGlassHostLayout) {
            LiquidGlassHostLayout liquidGlassHostLayout = (LiquidGlassHostLayout) getParent();
            int iSave = canvas.save();
            canvas.scale(ABERRATION / getScaleX(), ABERRATION / getScaleY(), (getWidth() * 0.5f) + f, (getHeight() * 0.5f) + f);
            canvas.translate(f - getX(), f - getY());
            liquidGlassHostLayout.drawTabMirror(canvas, this.mTabRowRef.get());
            canvas.restoreToCount(iSave);
        }
    }

    private void drawFallbackBackdrop(Canvas canvas, int i, int i2, float f) {
        this.mFallbackFill.setColor(this.mNight ? -15592942 : -328966);
        if (canvas.isHardwareAccelerated() && this.mPagerRef.get() != null) {
            ViewGeom.unscaledScreenPos(this, this.mSelf);
            int i3 = this.mPad;
            recordBackdrop((i3 * 2) + i, (i3 * 2) + i2, this.mSelf, this.mBackdropEffect);
            int iSave = canvas.save();
            canvas.clipPath(this.mClip);
            canvas.scale(ABERRATION / getScaleX(), ABERRATION / getScaleY(), i * 0.5f, i2 * 0.5f);
            int i4 = this.mPad;
            canvas.translate(-i4, -i4);
            canvas.drawRenderNode(this.mBackdropNode);
            canvas.restoreToCount(iSave);
        } else {
            canvas.drawRoundRect(0.0f, 0.0f, i, i2, f, f, this.mFallbackFill);
        }
        canvas.drawRoundRect(0.0f, 0.0f, i, i2, f, f, this.mPillSurface);
    }

    private void recordBackdrop(int i, int i2, int[] iArr, RenderEffect renderEffect) {
        ViewGroup viewGroup = this.mPagerRef.get();
        if (viewGroup == null) {
            return;
        }
        this.mPageNode.setPosition(0, 0, i, i2);
        RecordingCanvas recordingCanvasBeginRecording = this.mPageNode.beginRecording(i, i2);
        try {
            boolean z = this.mNight;
            int i3 = iArr[0];
            int i4 = this.mPad;
            Backdrop.draw(recordingCanvasBeginRecording, viewGroup, z, i3 - i4, iArr[1] - i4, i, i2);
            this.mPageNode.endRecording();
            this.mBackdropNode.setPosition(0, 0, i, i2);
            try {
                this.mBackdropNode.beginRecording(i, i2).drawRenderNode(this.mPageNode);
                this.mBackdropNode.endRecording();
                this.mBackdropNode.setRenderEffect(renderEffect);
            } catch (Throwable th) {
                this.mBackdropNode.endRecording();
                throw th;
            }
        } catch (Throwable th2) {
            this.mPageNode.endRecording();
            throw th2;
        }
    }

    @TargetApi(33)
    private RenderEffect tabBackdropEffect(int[] iArr, float f) {
        this.mTabBackdropClip.rewind();
        if (!(getParent() instanceof LiquidGlassHostLayout)) {
            return this.mBackdropEffect;
        }
        LiquidGlassHostLayout liquidGlassHostLayout = (LiquidGlassHostLayout) getParent();
        ViewGeom.unscaledScreenPos(liquidGlassHostLayout, this.mSrc);
        int iIndicatorInset = liquidGlassHostLayout.indicatorInset();
        float width = (liquidGlassHostLayout.getWidth() - liquidGlassHostLayout.getPaddingLeft()) - liquidGlassHostLayout.getPaddingRight();
        float height = ((liquidGlassHostLayout.getHeight() - liquidGlassHostLayout.getPaddingTop()) - liquidGlassHostLayout.getPaddingBottom()) - (iIndicatorInset * 2.0f);
        if (width <= 0.0f || height <= 0.0f) {
            return this.mBackdropEffect;
        }
        float paddingLeft = this.mSrc[0] + liquidGlassHostLayout.getPaddingLeft() + liquidGlassHostLayout.pillOffsetX();
        float y = this.mSrc[1] + getY();
        if (LiquidGlassModule.app() == HostApp.WECHAT) {
            float fPillScale = liquidGlassHostLayout.pillScale();
            float f2 = ABERRATION - fPillScale;
            paddingLeft += width * f2 * 0.5f;
            y += f2 * height * 0.5f;
            width *= fPillScale;
            height *= fPillScale;
        }
        float fMin = Math.min(width, height) * 0.5f;
        float f3 = paddingLeft - iArr[0];
        int i = this.mPad;
        float f4 = f3 + i;
        float f5 = (y - iArr[1]) + i;
        this.mTabBackdropClip.addRoundRect(f4, f5, f4 + width, f5 + height, fMin, fMin, Path.Direction.CW);
        RuntimeShader runtimeShader = this.mTabBackdropLens;
        int i2 = iArr[0];
        int i3 = this.mPad;
        float f6 = (iArr[1] - i3) - y;
        float f7 = f * TAB_BACKDROP_REFRACTION_DP;
        setLens(runtimeShader, width, height, (i2 - i3) - paddingLeft, f6, fMin, f7, f7, 0.0f);
        return RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(this.mTabBackdropLens, "content"), this.mBackdropEffect);
    }

    @TargetApi(33)
    private void setLens(RuntimeShader runtimeShader, float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8) {
        runtimeShader.setFloatUniform("size", f, f2);
        runtimeShader.setFloatUniform("offset", f3, f4);
        runtimeShader.setFloatUniform("cornerRadii", f5, f5, f5, f5);
        runtimeShader.setFloatUniform("refractionHeight", f6 * this.mDensity);
        runtimeShader.setFloatUniform("refractionAmount", (-f7) * this.mDensity);
        runtimeShader.setFloatUniform("depthEffect", 0.0f);
        runtimeShader.setFloatUniform("chromaticAberration", f8);
    }

    private void paintBackdrop(Canvas canvas, int i, int i2, float f) {
        float scaleX = ABERRATION / getScaleX();
        float scaleY = ABERRATION / getScaleY();
        int iSave = canvas.save();
        float f2 = i;
        float f3 = i2;
        canvas.scale(scaleX, scaleY, f2 * 0.5f, f3 * 0.5f);
        canvas.drawRenderNode(this.mPageNode);
        if (!this.mTabBackdropClip.isEmpty() && canvas.clipPath(this.mTabBackdropClip)) {
            canvas.drawRenderNode(this.mBackdropNode);
            canvas.drawRect(0.0f, 0.0f, f2, f3, this.mPillSurface);
        }
        canvas.restoreToCount(iSave);
        int iMin = Math.min(i, i2);
        int i3 = this.mPad;
        drawSurfaceTints(canvas, i3, i3, i - i3, i2 - i3, (iMin - (i3 * 2)) * 0.5f, f);
        drawTabMirror(canvas, this.mPad);
    }

    @TargetApi(33)
    private boolean drawLens(Canvas canvas, int i, int i2, float f, float f2) {
        if (this.mPagerRef.get() == null) {
            return false;
        }
        int i3 = this.mPad;
        int i4 = (i3 * 2) + i;
        int i5 = (i3 * 2) + i2;
        this.mNode.setPosition(0, 0, i4, i5);
        int[] iArr = this.mSelf;
        if (!ViewGeom.unscaledScreenPos(this, iArr)) {
            return false;
        }
        recordBackdrop(i4, i5, iArr, tabBackdropEffect(iArr, f2));
        try {
            paintBackdrop(this.mNode.beginRecording(i4, i5), i4, i5, f2);
            this.mNode.endRecording();
            float f3 = LiquidGlassModule.app() == HostApp.WECHAT ? WECHAT_ABERRATION : ABERRATION;
            int i6 = this.mPad;
            setLens(this.mLens, i, i2, -i6, -i6, f, f2 * REFRACTION_DP, f2 * AMOUNT_DP, f3);
            this.mNode.setRenderEffect(RenderEffect.createRuntimeShaderEffect(this.mLens, "content"));
            canvas.save();
            canvas.clipPath(this.mClip);
            int i7 = this.mPad;
            canvas.translate(-i7, -i7);
            canvas.drawRenderNode(this.mNode);
            canvas.restore();
            return true;
        } catch (Throwable th) {
            this.mNode.endRecording();
            throw th;
        }
    }
}
