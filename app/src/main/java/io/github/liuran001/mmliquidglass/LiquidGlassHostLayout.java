package io.github.liuran001.mmliquidglass;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LightingColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.util.HashMap;
import java.util.Map;

/* JADX INFO: loaded from: classes.dex */
final class LiquidGlassHostLayout extends FrameLayout {
    private static final int BLUR_RADIUS_LEGACY = 3;
    static final Object GLASS_TAG = new Object();
    private static final float SAMPLE_SCALE_LEGACY = 0.4f;
    private static final float SATURATION_BOOST = 1.08f;
    private int mAccentColor;
    private final Paint mAccentPaint;
    private int mActiveTab;
    private boolean mAncestorsBlocked;
    private final Paint mBackdropPaint;
    private final Path mBadgeExclusions;
    private ViewGroup mBar;
    private final Paint mBorderPaint;
    private final RectF mBounds;
    private int mCapturedDx;
    private int mCapturedDy;
    private int mCapturedH;
    private boolean mCapturedLastFrame;
    private int mCapturedW;
    private boolean mCapturing;
    private float mCornerRadius;
    private boolean mDarkMode;
    private boolean mSettingsPreview;
    private final float mDensity;
    private DragHandler mDragHandler;
    private float mGestureDownX;
    private float mGestureDownY;
    private final Paint mGlossPaint;
    private DropletPanel mIndicator;
    private float mMirrorScale;
    private float mPillOffsetX;
    private float mPillShadowScale;
    private ViewTreeObserver.OnPreDrawListener mPreDrawListener;
    private final Paint mPreviewPaint;
    private Bitmap mRegionBuf;
    private final int[] mRootLoc;
    private final float[] mRowOrigin;
    private final ViewGroup mSampleRoot;
    private boolean mSelectionInDroplet;
    private final Paint mSelectionPaint;
    private final int[] mSelfLoc;
    private int mShadowAlpha;
    private final Path mShadowClip;
    private int mShadowClipH;
    private int mShadowClipW;
    private boolean mShadowHidden;
    private float mShadowOffsetY;
    private int mShadowPad;
    private final Paint mShadowPaint;
    private final RectF mTabBounds;
    private RenderNode mTabLayer;
    private float mTabPosition;
    private final ClockThrottle mThemeProbe;
    private boolean mThemeProbed;
    private final Paint mTintPaint;
    private final int mTouchSlop;
    private GlassTuner mTuner;

    interface DragHandler {
        boolean hasIndicatorGesture();

        boolean onIntercept(MotionEvent motionEvent);

        boolean onTouch(MotionEvent motionEvent);

        void resetGesture();
    }

    interface GlassTuner {
        void onSize(int i, int i2, float f);

        void onTheme(boolean z);
    }

    int indicatorInset() {
        return Math.round(this.mDensity * 4.0f);
    }

    float pillScale() {
        return this.mPillShadowScale;
    }

    float pillOffsetX() {
        return this.mPillOffsetX;
    }

    void setPillTransform(float f, float f2) {
        if (this.mPillOffsetX == f2 && this.mPillShadowScale == f) {
            return;
        }
        ViewGroup viewGroup = this.mBar;
        viewGroup.setTranslationX(viewGroup.getTranslationX() + (f2 - this.mPillOffsetX));
        this.mPillOffsetX = f2;
        this.mPillShadowScale = f;
        invalidate();
    }

    void setTabHighlight(float f, int i, float f2) {
        boolean z = f2 > 0.001f;
        float fPreviewTabScale = DropletPanel.previewTabScale(f2);
        if (f == this.mTabPosition && i == this.mActiveTab && z == this.mSelectionInDroplet && fPreviewTabScale == this.mMirrorScale) {
            return;
        }
        this.mTabPosition = f;
        this.mActiveTab = i;
        this.mSelectionInDroplet = z;
        this.mMirrorScale = fPreviewTabScale;
        invalidate();
    }

    void setSettingsPreview() {
        mSettingsPreview = true;
        setTabHighlight(0, 0, 0f);
    }

    void setIndicator(DropletPanel dropletPanel) {
        this.mIndicator = dropletPanel;
        setChildrenDrawingOrderEnabled(true);
    }

    @Override // android.view.ViewGroup
    protected int getChildDrawingOrder(int i, int i2) {
        if (this.mIndicator != null && !this.mSelectionInDroplet) {
            int iIndexOfChild = indexOfChild(this.mBar);
            int iIndexOfChild2 = indexOfChild(this.mIndicator);
            if (iIndexOfChild >= 0 && iIndexOfChild2 > iIndexOfChild) {
                if (i2 == iIndexOfChild) {
                    return iIndexOfChild2;
                }
                if (i2 == iIndexOfChild2) {
                    return iIndexOfChild;
                }
            }
        }
        return i2;
    }

    void setShadowOffsetY(float f, float f2) {
        boolean z = f == Float.MAX_VALUE;
        int iRound = Math.round(Math.max(0.0f, Math.min(1.0f, f2)) * 255.0f);
        if (this.mShadowHidden == z && this.mShadowOffsetY == f && this.mShadowAlpha == iRound) {
            return;
        }
        this.mShadowHidden = z;
        if (z) {
            f = 0.0f;
        }
        this.mShadowOffsetY = f;
        this.mShadowAlpha = iRound;
        invalidate();
    }

    void setupShadow(float f) {
        int iRound = Math.round(14.0f * f);
        this.mShadowPad = iRound;
        setPadding(iRound, iRound, iRound, iRound);
        this.mShadowPaint.setColor(-16777216);
        this.mShadowPaint.setShadowLayer(10.0f * f, 0.0f, f * 2.0f, mDarkMode ? 0x33000000 : 0x1a000000);
        invalidate();
    }

    int shadowPad() {
        return this.mShadowPad;
    }

    private void drawPillShadow(Canvas canvas) {
        int i = this.mShadowPad;
        if (i <= 0 || this.mShadowHidden || this.mShadowAlpha == 0) {
            return;
        }
        float f = i;
        float f2 = i;
        float width = getWidth() - this.mShadowPad;
        float height = getHeight() - this.mShadowPad;
        if (width <= f || height <= f2) {
            return;
        }
        float f3 = (height - f2) * 0.5f;
        int iSave = canvas.save();
        canvas.translate(this.mPillOffsetX, this.mShadowOffsetY);
        float f4 = this.mPillShadowScale;
        canvas.scale(f4, f4, (f + width) * 0.5f, (f2 + height) * 0.5f);
        if (this.mShadowClipW != getWidth() || this.mShadowClipH != getHeight()) {
            this.mShadowClip.reset();
            this.mShadowClip.addRoundRect(f, f2, width, height, f3, f3, Path.Direction.CW);
            this.mShadowClipW = getWidth();
            this.mShadowClipH = getHeight();
        }
        canvas.clipOutPath(this.mShadowClip);
        int alpha = this.mShadowPaint.getAlpha();
        this.mShadowPaint.setAlpha(this.mShadowAlpha);
        canvas.drawRoundRect(f, f2, width, height, f3, f3, this.mShadowPaint);
        this.mShadowPaint.setAlpha(alpha);
        canvas.restoreToCount(iSave);
    }

    void setDragHandler(DragHandler dragHandler) {
        this.mDragHandler = dragHandler;
    }

    @Override // android.view.ViewGroup, android.view.ViewParent
    public void requestDisallowInterceptTouchEvent(boolean z) {
        DragHandler dragHandler;
        if (z && (dragHandler = this.mDragHandler) != null && dragHandler.hasIndicatorGesture()) {
            return;
        }
        super.requestDisallowInterceptTouchEvent(z);
    }

    private void protectGestureFromAncestors(MotionEvent motionEvent) {
        int actionMasked = motionEvent.getActionMasked();
        ViewParent parent = getParent();
        if (parent == null) {
            return;
        }
        if (actionMasked == 0) {
            this.mGestureDownX = motionEvent.getX();
            this.mGestureDownY = motionEvent.getY();
            this.mAncestorsBlocked = true;
            parent.requestDisallowInterceptTouchEvent(true);
            return;
        }
        if (actionMasked == 2 && this.mAncestorsBlocked) {
            float x = motionEvent.getX() - this.mGestureDownX;
            float y = motionEvent.getY() - this.mGestureDownY;
            if (Math.abs(y) <= Math.max(this.mTouchSlop, 50.0f) || Math.abs(y) <= Math.abs(x)) {
                return;
            }
            this.mAncestorsBlocked = false;
            parent.requestDisallowInterceptTouchEvent(false);
            return;
        }
        if ((actionMasked == 1 || actionMasked == 3) && this.mAncestorsBlocked) {
            this.mAncestorsBlocked = false;
            parent.requestDisallowInterceptTouchEvent(false);
        }
    }

    @Override // android.view.ViewGroup
    public boolean onInterceptTouchEvent(MotionEvent motionEvent) {
        protectGestureFromAncestors(motionEvent);
        try {
            DragHandler dragHandler = this.mDragHandler;
            if (dragHandler != null && dragHandler.onIntercept(motionEvent)) {
                return true;
            }
        } catch (Throwable th) {
            LiquidGlassModule.logErr("drag intercept failed", th);
        }
        return super.onInterceptTouchEvent(motionEvent);
    }

    @Override // android.view.View
    public boolean onTouchEvent(MotionEvent motionEvent) {
        protectGestureFromAncestors(motionEvent);
        try {
            DragHandler dragHandler = this.mDragHandler;
            if (dragHandler != null && dragHandler.onTouch(motionEvent)) {
                return true;
            }
        } catch (Throwable th) {
            LiquidGlassModule.logErr("drag touch failed", th);
        }
        return super.onTouchEvent(motionEvent);
    }

    LiquidGlassHostLayout(Context context, ViewGroup viewGroup, ViewGroup viewGroup2) {
        super(context);
        this.mThemeProbe = new ClockThrottle(300L, new LiquidGlassHostLayout$$ExternalSyntheticLambda0(this));
        this.mShadowPaint = new Paint(1);
        this.mShadowClip = new Path();
        this.mShadowAlpha = 255;
        this.mPillShadowScale = 1.0f;
        this.mActiveTab = -1;
        this.mMirrorScale = 1.0f;
        this.mTabBounds = new RectF();
        this.mAccentPaint = new Paint();
        this.mPreviewPaint = new Paint();
        this.mRowOrigin = new float[2];
        this.mSelectionPaint = new Paint();
        this.mBadgeExclusions = new Path();
        this.mBackdropPaint = new Paint(1);
        this.mTintPaint = new Paint(1);
        this.mGlossPaint = new Paint(1);
        this.mBorderPaint = new Paint(1);
        this.mBounds = new RectF();
        this.mRootLoc = new int[2];
        this.mSelfLoc = new int[2];
        this.mShadowClipW = -1;
        this.mShadowClipH = -1;
        this.mSampleRoot = viewGroup;
        this.mBar = viewGroup2;
        this.mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        this.mDensity = context.getResources().getDisplayMetrics().density;
        Boolean boolDetectDarkFromText = detectDarkFromText(viewGroup2);
        this.mDarkMode = resolveDark(context, boolDetectDarkFromText);
        setTag(GLASS_TAG);
        setWillNotDraw(false);
        setupPaints();
        LiquidGlassModule.log(4, "host created: sdk=" + Build.VERSION.SDK_INT + " dark=" + this.mDarkMode + " source=" + darkSource(boolDetectDarkFromText) + " uiMode=" + isSystemNight(context) + " textProbe=" + boolDetectDarkFromText);
    }

    private static boolean resolveDark(Context context, Boolean bool) {
        HostApp hostAppApp = LiquidGlassModule.app();
        if (hostAppApp != null && hostAppApp.preferTextColorProbe && bool != null) {
            return bool.booleanValue();
        }
        return isSystemNight(context);
    }

    private static String darkSource(Boolean bool) {
        HostApp hostAppApp = LiquidGlassModule.app();
        return (hostAppApp == null || !hostAppApp.preferTextColorProbe || bool == null) ? "uiMode" : "text-color";
    }

    void setGlassTuner(GlassTuner glassTuner) {
        this.mTuner = glassTuner;
        if (glassTuner != null) {
            glassTuner.onTheme(this.mDarkMode);
        }
    }

    private static boolean isSystemNight(Context context) {
        return (context.getResources().getConfiguration().uiMode & 48) == 32;
    }

    static Boolean detectDarkFromText(ViewGroup viewGroup) {
        if (viewGroup == null) {
            return null;
        }
        try {
            Map<Integer, Integer> map = new HashMap<>();
            collectTextColors(viewGroup, map);
            int iIntValue = 0;
            int iIntValue2 = 0;
            for (Map.Entry<Integer, Integer> entry : map.entrySet()) {
                if (entry.getValue() > iIntValue) {
                    iIntValue = entry.getValue();
                    iIntValue2 = entry.getKey();
                }
            }
            if (iIntValue == 0) {
                return null;
            }
            return Boolean.valueOf((((((float) Color.red(iIntValue2)) * 0.299f) + (((float) Color.green(iIntValue2)) * 0.587f)) + (((float) Color.blue(iIntValue2)) * 0.114f)) / 255.0f > 0.5f);
        } catch (Throwable unused) {
            return null;
        }
    }

    private static void collectTextColors(View view, Map<Integer, Integer> map) {
        ColorStateList textColors;
        if (view.getVisibility() != View.VISIBLE) {
            return;
        }
        if (view instanceof TextView) {
            TextView textView = (TextView) view;
            if (textView.getBackground() != null || textView.getText() == null || textView.getText().length() <= 0 || (textColors = textView.getTextColors()) == null) {
                return;
            }
            int defaultColor = textColors.getDefaultColor() | (-16777216);
            Integer num = map.get(Integer.valueOf(defaultColor));
            map.put(Integer.valueOf(defaultColor), Integer.valueOf(num != null ? 1 + num.intValue() : 1));
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup viewGroup = (ViewGroup) view;
            for (int i = 0; i < viewGroup.getChildCount(); i++) {
                collectTextColors(viewGroup.getChildAt(i), map);
            }
        }
    }

    private void setupPaints() {
        if (this.mDarkMode) {
            this.mTintPaint.setColor(855638016);
            this.mBorderPaint.setColor(536870911);
            this.mBackdropPaint.setColor(1073741824);
        } else {
            this.mTintPaint.setColor(1308622847);
            this.mBorderPaint.setColor(788529151);
            this.mBackdropPaint.setColor(-1929379841);
        }
        this.mBorderPaint.setStyle(Paint.Style.STROKE);
        this.mBorderPaint.setStrokeWidth(Math.max(this.mDensity * 0.8f, 0.75f));
        if (getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        this.mGlossPaint.setShader(new LinearGradient(0.0f, 0.0f, 0.0f, getHeight() * 0.45f, this.mDarkMode ? 352321535 : 822083583, 16777215, Shader.TileMode.CLAMP));
    }

    void attach() {
        detach();
        this.mPreDrawListener = new LiquidGlassHostLayout$$ExternalSyntheticLambda1(this);
        this.mSampleRoot.getViewTreeObserver().addOnPreDrawListener(this.mPreDrawListener);
        invalidate();
        playRevealAnimation();
    }

    /* JADX INFO: renamed from: lambda$attach$0$io-github-liuran001-mmliquidglass-LiquidGlassHostLayout, reason: not valid java name */
    /* synthetic */ boolean m14xf8b285a9() {
        if (this.mCapturing || !isAttachedToWindow() || getVisibility() != View.VISIBLE || getWidth() <= 0 || getHeight() <= 0) {
            return true;
        }
        capture();
        return true;
    }

    void detach() {
        if (this.mPreDrawListener != null) {
            this.mSampleRoot.getViewTreeObserver().removeOnPreDrawListener(this.mPreDrawListener);
            this.mPreDrawListener = null;
        }
        this.mThemeProbe.cancel();
    }

    @Override // android.view.ViewGroup, android.view.View
    protected void onDetachedFromWindow() {
        DragHandler dragHandler = this.mDragHandler;
        if (dragHandler != null) {
            dragHandler.resetGesture();
        }
        detach();
        super.onDetachedFromWindow();
    }

    @Override // android.view.View
    protected void onSizeChanged(int i, int i2, int i3, int i4) {
        super.onSizeChanged(i, i2, i3, i4);
        float f = i2;
        this.mBounds.set(0.0f, 0.0f, i, f);
        float fMin = Math.min(0.46f * f, this.mDensity * 30.0f);
        this.mCornerRadius = fMin;
        GlassTuner glassTuner = this.mTuner;
        if (glassTuner != null) {
            int i5 = this.mShadowPad;
            glassTuner.onSize(i - (i5 * 2), i2 - (i5 * 2), fMin);
        } else {
            this.mGlossPaint.setShader(new LinearGradient(0.0f, 0.0f, 0.0f, f * 0.45f, this.mDarkMode ? 536870911 : 1090519039, 16777215, Shader.TileMode.CLAMP));
        }
    }

    private void capture() {
        boolean z = true;
        try {
            this.mCapturing = true;
            this.mThemeProbe.request();
            if (this.mTuner != null) {
                this.mCapturing = false;
                return;
            }
            int width = getWidth();
            int height = getHeight();
            if (width > 0 && height > 0 && this.mSampleRoot.getWidth() > 0) {
                if (!this.mSampleRoot.isShown()) {
                    this.mCapturedLastFrame = false;
                    this.mCapturing = false;
                    return;
                }
                this.mSampleRoot.getLocationOnScreen(this.mRootLoc);
                getLocationOnScreen(this.mSelfLoc);
                int[] iArr = this.mSelfLoc;
                int i = iArr[0];
                int[] iArr2 = this.mRootLoc;
                int i2 = i - iArr2[0];
                int i3 = iArr[1] - iArr2[1];
                if (this.mRegionBuf != null && this.mCapturedLastFrame && !this.mSampleRoot.isDirty() && i2 == this.mCapturedDx && i3 == this.mCapturedDy && width == this.mCapturedW && height == this.mCapturedH) {
                    z = false;
                }
                this.mCapturedLastFrame = z;
                if (!z) {
                    this.mCapturing = false;
                    return;
                }
                this.mCapturedDx = i2;
                this.mCapturedDy = i3;
                this.mCapturedW = width;
                this.mCapturedH = height;
                ensureRegionBuffer(width, height);
                Canvas canvas = new Canvas(this.mRegionBuf);
                canvas.save();
                canvas.clipRect(0.0f, 0.0f, width, height);
                canvas.scale(SAMPLE_SCALE_LEGACY, SAMPLE_SCALE_LEGACY);
                canvas.translate(-i2, -i3);
                int visibility = getVisibility();
                setVisibility(View.INVISIBLE);
                try {
                    this.mSampleRoot.draw(canvas);
                    setVisibility(visibility);
                    canvas.restore();
                    applySaturationBoost(this.mRegionBuf);
                    StackBlur.blur(this.mRegionBuf, 3);
                    invalidate();
                } catch (Throwable th) {
                    setVisibility(visibility);
                    canvas.restore();
                    throw th;
                }
            }
            this.mCapturing = false;
        } catch (Throwable th2) {
            try {
                LiquidGlassModule.logErr("capture failed", th2);
            } finally {
                this.mCapturing = false;
            }
        }
    }

    private void ensureRegionBuffer(int i, int i2) {
        int iMax = Math.max(Math.round(i * SAMPLE_SCALE_LEGACY), 1);
        int iMax2 = Math.max(Math.round(i2 * SAMPLE_SCALE_LEGACY), 1);
        Bitmap bitmap = this.mRegionBuf;
        if (bitmap == null || bitmap.isRecycled() || this.mRegionBuf.getWidth() != iMax || this.mRegionBuf.getHeight() != iMax2) {
            Bitmap bitmap2 = this.mRegionBuf;
            this.mRegionBuf = Bitmap.createBitmap(iMax, iMax2, Bitmap.Config.ARGB_8888);
            if (bitmap2 == null || bitmap2.isRecycled()) {
                return;
            }
            bitmap2.recycle();
            return;
        }
        this.mRegionBuf.eraseColor(0);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void probeTheme() {
        HostApp hostAppApp = LiquidGlassModule.app();
        boolean zResolveDark = resolveDark(getContext(), (hostAppApp == null || !hostAppApp.preferTextColorProbe) ? null : detectDarkFromText(this.mBar));
        if (!this.mThemeProbed) {
            this.mThemeProbed = true;
            LiquidGlassModule.log(4, "theme probe first sample: dark=" + zResolveDark + " current=" + this.mDarkMode);
        }
        if (zResolveDark != this.mDarkMode) {
            this.mDarkMode = zResolveDark;
            GlassTuner glassTuner = this.mTuner;
            if (glassTuner != null) {
                glassTuner.onTheme(zResolveDark);
            }
            setupPaints();
            setupShadow(mDensity);
            invalidate();
            LiquidGlassModule.log(4, "theme switched: dark=" + this.mDarkMode);
        }
    }

    private void applySaturationBoost(Bitmap bitmap) {
        ColorMatrix colorMatrix = new ColorMatrix();
        colorMatrix.setSaturation(SATURATION_BOOST);
        Paint paint = new Paint();
        paint.setColorFilter(new ColorMatrixColorFilter(colorMatrix));
        new Canvas(bitmap).drawBitmap(bitmap, 0.0f, 0.0f, paint);
    }

    @Override // android.view.ViewGroup
    protected boolean drawChild(Canvas canvas, View view, long j) {
        boolean zDrawChild;
        if (view != this.mBar || (this.mActiveTab < 0 && !mDarkMode && GlassConfig.tabColor == TabTint.ORIGINAL)) {
            return super.drawChild(canvas, view, j);
        }
        ViewGroup viewGroupFindTabRow = TabBarBridge.findTabRow(this.mBar);
        this.mBadgeExclusions.rewind();
        if (viewGroupFindTabRow != null && ViewGeom.drawingPositionIn(viewGroupFindTabRow, this, this.mRowOrigin)) {
            float[] fArr = this.mRowOrigin;
            DropletPanel.rowBadgePath(viewGroupFindTabRow, fArr[0], fArr[1], this.mBadgeExclusions);
        }
        boolean z = Build.VERSION.SDK_INT >= 29 && canvas.isHardwareAccelerated() && getWidth() > 0 && getHeight() > 0;
        if (z) {
            if (this.mTabLayer == null) {
                this.mTabLayer = new RenderNode("glass native tabs");
            }
            this.mTabLayer.setPosition(0, 0, getWidth(), getHeight());
            try {
                zDrawChild = super.drawChild(this.mTabLayer.beginRecording(), view, j);
                this.mTabLayer.endRecording();
            } catch (Throwable th) {
                this.mTabLayer.endRecording();
                throw th;
            }
        } else {
            zDrawChild = false;
        }
        return drawTabs(canvas, viewGroupFindTabRow, j, z, false) || zDrawChild;
    }

    void drawTabMirror(Canvas canvas, ViewGroup viewGroup) {
        if (!this.mSelectionInDroplet || viewGroup == null) {
            return;
        }
        drawTabs(canvas, viewGroup, getDrawingTime(), canvas.isHardwareAccelerated() && this.mTabLayer != null, true);
    }

    private boolean drawTabs(Canvas canvas, ViewGroup viewGroup, long j, boolean z, boolean z2) {
        boolean zDrawTabPass;
        boolean z3;
        ViewGroup viewGroup2 = viewGroup;
        HostApp hostAppApp = LiquidGlassModule.app();
        int tint = GlassConfig.tabColor;
        boolean custom = tint != TabTint.ORIGINAL;
        if (mDarkMode) tint = TabTint.nightInk(tint);
        float f = hostAppApp == HostApp.WECHAT ? 0.82f : 0.35f;
        if (this.mSelectionInDroplet && hostAppApp == HostApp.WECHAT) {
            f = 0.55f;
        }
        float f2 = mDarkMode ? (custom ? .88f : .78f) : custom && hostAppApp == HostApp.QQ ? .78f : f;
        this.mSelectionPaint.setColorFilter(custom || mDarkMode
                ? TabColors.tint(tint, false) : TabColors.NEUTRAL);
        int iSave = canvas.save();
        canvas.clipOutPath(this.mBadgeExclusions);
        if (viewGroup2 == null || this.mActiveTab < 0) {
            this.mSelectionPaint.setAlpha(255);
            zDrawTabPass = drawTabPass(canvas, j, z, this.mSelectionPaint);
        } else {
            int iSelectedIndex = hostAppApp == HostApp.QQ ? TabBarBridge.selectedIndex(viewGroup) : -1;
            if (hostAppApp == HostApp.QQ && iSelectedIndex < 0 && !mSettingsPreview) iSelectedIndex = this.mActiveTab;
            boolean z5 = false;
            if (!custom) {
                int iAccentColour = this.mIndicator == null ? 0xff0099ff : this.mIndicator.accentColour(viewGroup2);
                if (mDarkMode) iAccentColour = TabTint.nightInk(iAccentColour);
                if (iAccentColour != this.mAccentColor || this.mAccentPaint.getColorFilter() == null) {
                    this.mAccentColor = iAccentColour;
                    this.mAccentPaint.setColorFilter(new LightingColorFilter(0, iAccentColour));
                }
            }
            int i = iSelectedIndex;
            int i2 = 0;
            int i3 = 0;
            zDrawTabPass = false;
            while (i3 < viewGroup.getChildCount()) {
                View childAt = viewGroup2.getChildAt(i3);
                if (childAt.getVisibility() == View.GONE) {
                    i3 = i3;
                    z3 = z5;
                } else {
                    if (childAt.getVisibility() != View.VISIBLE || childAt.getWidth() <= 0 || childAt.getHeight() <= 0 || !ViewGeom.drawingPositionIn(childAt, this, this.mRowOrigin)) {
                        i3 = i3;
                        z3 = z5;
                    } else {
                        boolean z6 = i2 == this.mActiveTab ? true : z5;
                        boolean z7 = (!z6 || (this.mSelectionInDroplet && !z2)) ? z5 : true;
                        float fTabProximity = DropletDragController.tabProximity(this.mTabPosition, i2);
                        this.mSelectionPaint.setAlpha(z7 ? 255 : Math.round((f2 + ((1.0f - f2) * fTabProximity)) * 255.0f));
                        Paint paint = this.mSelectionPaint;
                        if (custom && i2 == i) {
                            this.mPreviewPaint.setColorFilter(TabColors.tint(tint, true));
                            this.mPreviewPaint.setAlpha(this.mSelectionPaint.getAlpha());
                            paint = this.mPreviewPaint;
                        } else if (z7 && !custom) {
                            paint = i2 == i ? null : this.mAccentPaint;
                        }
                        Paint paint2 = paint;
                        float f3 = (fTabProximity * 0.12f) + 0.88f;
                        if (z2 && z6) {
                            f3 = this.mMirrorScale;
                        }
                        float[] fArr = this.mRowOrigin;
                        z3 = false;
                        float f4 = fArr[0];
                        float f5 = fArr[1];
                        this.mTabBounds.set(f4, f5, childAt.getWidth() + f4, childAt.getHeight() + f5);
                        int iSave2 = canvas.save();
                        canvas.scale(f3, f3, this.mTabBounds.centerX(), this.mTabBounds.centerY());
                        if (canvas.clipRect(this.mTabBounds) && canvas.clipOutPath(this.mBadgeExclusions)) {
                            zDrawTabPass |= drawTabPass(canvas, j, z, paint2);
                        }
                        canvas.restoreToCount(iSave2);
                    }
                    i2++;
                }
                i3++;
                viewGroup2 = viewGroup;
                z5 = z3;
            }
        }
        canvas.restoreToCount(iSave);
        if (!this.mBadgeExclusions.isEmpty()) {
            int iSave3 = canvas.save();
            if (canvas.clipPath(this.mBadgeExclusions)) {
                zDrawTabPass |= drawTabPass(canvas, j, z, null);
            }
            canvas.restoreToCount(iSave3);
        }
        return zDrawTabPass;
    }

    private boolean drawTabPass(Canvas canvas, long j, boolean z, Paint paint) {
        boolean zDrawChild = false;
        int iSaveLayer = paint == null ? 0 : canvas.saveLayer(null, paint);
        if (Build.VERSION.SDK_INT >= 29 && z) {
            canvas.drawRenderNode(this.mTabLayer);
        } else {
            zDrawChild = super.drawChild(canvas, this.mBar, j);
        }
        if (paint != null) {
            canvas.restoreToCount(iSaveLayer);
        }
        return zDrawChild;
    }

    @Override // android.view.View
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        drawPillShadow(canvas);
        if (this.mTuner == null && getWidth() > 0 && getHeight() > 0) {
            drawLegacyFrost(canvas);
        }
    }

    private void drawLegacyFrost(Canvas canvas) {
        float f = this.mCornerRadius;
        Bitmap bitmap = this.mRegionBuf;
        if (bitmap != null && !bitmap.isRecycled()) {
            BitmapShader bitmapShader = new BitmapShader(this.mRegionBuf, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix matrix = new Matrix();
            matrix.setScale(getWidth() / this.mRegionBuf.getWidth(), getHeight() / this.mRegionBuf.getHeight());
            bitmapShader.setLocalMatrix(matrix);
            this.mBackdropPaint.setShader(bitmapShader);
        } else {
            this.mBackdropPaint.setShader(null);
            this.mBackdropPaint.setColor(this.mDarkMode ? 1342177280 : -1929379841);
        }
        canvas.drawRoundRect(this.mBounds, f, f, this.mBackdropPaint);
        canvas.drawRoundRect(this.mBounds, f, f, this.mTintPaint);
        canvas.drawRoundRect(this.mBounds, f, f, this.mGlossPaint);
        float strokeWidth = this.mBorderPaint.getStrokeWidth() * 0.5f;
        float f2 = f - strokeWidth;
        canvas.drawRoundRect(new RectF(strokeWidth, strokeWidth, getWidth() - strokeWidth, getHeight() - strokeWidth), f2, f2, this.mBorderPaint);
    }

    private void playRevealAnimation() {
        try {
            setPivotX(getWidth() * 0.5f);
            setPivotY(getHeight());
            setScaleY(0.86f);
            setAlpha(0.0f);
            animate().alpha(1.0f).scaleY(1.0f).setDuration(380L).setInterpolator(new OvershootInterpolator(1.1f)).start();
        } catch (Throwable unused) {
        }
    }
}
