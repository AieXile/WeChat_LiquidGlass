package io.github.liuran001.mmliquidglass;

import android.os.SystemClock;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import java.lang.ref.WeakReference;

/* JADX INFO: loaded from: classes.dex */
final class DropletDragController implements LiquidGlassHostLayout.DragHandler {
    private static final float BAR_GROWTH_DP = 16.0f;
    private static final PathInterpolator EASE_OUT = new PathInterpolator(0.0f, 0.0f, 0.58f, 1.0f);
    private static final float PANEL_OFFSET_DP = 4.0f;
    private static final float PRESSED_SCALE = 1.3928572f;
    private static final float SETTLE_FRACTION = 0.025f;
    private static final float STRETCH_LIMIT = 0.2f;
    private static final float WECHAT_BAR_SHRINK_DP = 12.0f;
    private final float mDensity;
    private float mDownX;
    private float mDownY;
    private boolean mDragging;
    private final WeakReference<View> mDropletRef;
    private boolean mFrameScheduled;
    private float mGestureStartValue;
    private long mLastFrameNs;
    private long mLastSampleMs;
    private float mLastSampleValue;
    private float mLastX;
    private boolean mReleasePending;
    private int mSelectionAtDown;
    private WeakReference<ViewGroup> mTabRowRef;
    private final int mTouchSlop;
    private WeakReference<View> mPillRef = new WeakReference<>(null);
    private WeakReference<LiquidGlassHostLayout> mHostRef = new WeakReference<>(null);
    private final Spring mDragOffset = new Spring(1.0f, 300.0f, 0.5f, 0.0f);
    private int mPointerId = -1;
    private int mSelectedIndex = -1;
    private int mDestinationIndex = -1;
    private final int[] mPos = new int[2];
    private final Spring mValue = new Spring(1.0f, 1000.0f, 0.001f, 0.0f);
    private final Spring mVelocity = new Spring(0.5f, 300.0f, 0.010000001f, 0.0f);
    private final Spring mPress = new Spring(1.0f, 1000.0f, 0.001f, 0.0f);
    private final Spring mScaleX = new Spring(0.6f, 250.0f, 0.001f, 1.0f);
    private final Spring mScaleY = new Spring(0.7f, 250.0f, 0.001f, 1.0f);

    private static float clamp(float f, float f2, float f3) {
        if (f < f2) {
            return f2;
        }
        return f > f3 ? f3 : f;
    }

    void setPill(View view) {
        this.mPillRef = new WeakReference<>(view);
    }

    void setHost(LiquidGlassHostLayout liquidGlassHostLayout) {
        this.mHostRef = new WeakReference<>(liquidGlassHostLayout);
    }

    void refreshLayout() {
        apply();
    }

    DropletDragController(View view, ViewGroup viewGroup) {
        this.mDropletRef = new WeakReference<>(view);
        this.mTabRowRef = new WeakReference<>(viewGroup);
        this.mTouchSlop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
        this.mDensity = view.getResources().getDisplayMetrics().density;
    }

    void setTabRow(ViewGroup viewGroup) {
        this.mTabRowRef = new WeakReference<>(viewGroup);
        this.mSelectedIndex = -1;
        resetGesture();
    }

    @Override // io.github.liuran001.mmliquidglass.LiquidGlassHostLayout.DragHandler
    public void resetGesture() {
        this.mPointerId = -1;
        this.mDragging = false;
        this.mReleasePending = false;
        this.mLastSampleMs = 0L;
        this.mLastFrameNs = 0L;
        float fTabCount = tabCount(this.mTabRowRef.get()) - 1.0f;
        int i = this.mSelectedIndex;
        this.mDestinationIndex = i;
        Spring spring = this.mValue;
        spring.snapTo(clamp(i >= 0 ? i : spring.value(), 0.0f, fTabCount));
        this.mDragOffset.snapTo(0.0f);
        this.mVelocity.snapTo(0.0f);
        this.mPress.snapTo(0.0f);
        this.mScaleX.snapTo(1.0f);
        this.mScaleY.snapTo(1.0f);
        apply();
    }

    void animateToIndex(int i, boolean z) {
        this.mSelectedIndex = Math.round(clamp(i, 0.0f, tabCount(this.mTabRowRef.get()) - 1.0f));
        if (hasIndicatorGesture()) {
            return;
        }
        int i2 = this.mSelectedIndex;
        this.mDestinationIndex = i2;
        float f = i2;
        if (z || Math.abs(this.mValue.target() - f) >= 0.01f) {
            if (z) {
                this.mReleasePending = false;
                this.mDragOffset.snapTo(0.0f);
                this.mValue.snapTo(f);
                this.mVelocity.snapTo(0.0f);
                this.mPress.snapTo(0.0f);
                this.mScaleX.snapTo(1.0f);
                this.mScaleY.snapTo(1.0f);
                apply();
                return;
            }
            this.mValue.animateTo(f);
            schedule();
        }
    }

    @Override // io.github.liuran001.mmliquidglass.LiquidGlassHostLayout.DragHandler
    public boolean hasIndicatorGesture() {
        return this.mPointerId != -1;
    }

    @Override // io.github.liuran001.mmliquidglass.LiquidGlassHostLayout.DragHandler
    public boolean onIntercept(MotionEvent motionEvent) {
        int actionMasked = motionEvent.getActionMasked();
        if (actionMasked == 0) {
            this.mDragging = false;
            this.mPointerId = -1;
            if (overDroplet(motionEvent)) {
                this.mPointerId = motionEvent.getPointerId(0);
                float x = motionEvent.getX();
                this.mLastX = x;
                this.mDownX = x;
                this.mDownY = motionEvent.getY();
                this.mGestureStartValue = this.mValue.target();
                this.mSelectionAtDown = this.mSelectedIndex;
                Spring spring = this.mDragOffset;
                spring.snapTo(spring.value());
                press();
                schedule();
            }
            return false;
        }
        if (actionMasked != 1) {
            if (actionMasked == 2) {
                if (this.mDragging) {
                    return true;
                }
                int iFindPointerIndex = motionEvent.findPointerIndex(this.mPointerId);
                if (iFindPointerIndex < 0) {
                    return false;
                }
                float x2 = motionEvent.getX(iFindPointerIndex) - this.mDownX;
                float y = motionEvent.getY(iFindPointerIndex) - this.mDownY;
                if (Math.abs(x2) <= this.mTouchSlop || Math.abs(x2) <= Math.abs(y)) {
                    return false;
                }
                this.mDragging = true;
                dragTo(motionEvent.getX(iFindPointerIndex));
                return true;
            }
            if (actionMasked != 3) {
                if (actionMasked != 6) {
                    return false;
                }
                switchPointer(motionEvent);
                return false;
            }
        }
        if (hasIndicatorGesture()) {
            this.mPointerId = -1;
            int i = this.mSelectedIndex;
            if (i >= 0 && i != this.mSelectionAtDown) {
                this.mDestinationIndex = i;
                this.mValue.animateTo(i);
            }
            release();
        }
        return false;
    }

    @Override // io.github.liuran001.mmliquidglass.LiquidGlassHostLayout.DragHandler
    public boolean onTouch(MotionEvent motionEvent) {
        float fValue;
        ViewGroup viewGroup = this.mTabRowRef.get();
        if (!hasIndicatorGesture() || viewGroup == null) {
            return false;
        }
        if (!this.mDragging) {
            onIntercept(motionEvent);
            return true;
        }
        int actionMasked = motionEvent.getActionMasked();
        if (actionMasked != 1) {
            if (actionMasked == 2) {
                int iFindPointerIndex = motionEvent.findPointerIndex(this.mPointerId);
                if (iFindPointerIndex >= 0) {
                    dragTo(motionEvent.getX(iFindPointerIndex));
                }
                return true;
            }
            if (actionMasked != 3) {
                if (actionMasked != 6) {
                    return true;
                }
                switchPointer(motionEvent);
                return true;
            }
        }
        boolean z = motionEvent.getActionMasked() == 3;
        int iRound = this.mSelectedIndex;
        if (iRound < 0) {
            iRound = TabBarBridge.selectedIndex(viewGroup);
        }
        if (z) {
            fValue = iRound >= 0 ? iRound : this.mGestureStartValue;
        } else {
            fValue = this.mValue.value();
        }
        int iNearestTab = nearestTab(fValue, tabCount(viewGroup));
        this.mDestinationIndex = iNearestTab;
        this.mValue.animateTo(iNearestTab);
        this.mVelocity.animateTo(0.0f);
        this.mPointerId = -1;
        this.mDragging = false;
        release();
        View viewTabAt = TabBarBridge.tabAt(viewGroup, iNearestTab);
        if (!z && iNearestTab != iRound && (viewTabAt == null || !viewTabAt.performClick())) {
            if (iRound < 0) {
                iRound = Math.round(this.mGestureStartValue);
            }
            this.mDestinationIndex = iRound;
            this.mValue.animateTo(iRound);
        }
        return true;
    }

    private void switchPointer(MotionEvent motionEvent) {
        int actionIndex = motionEvent.getActionIndex();
        if (motionEvent.getPointerId(actionIndex) != this.mPointerId) {
            return;
        }
        int i = actionIndex == 0 ? 1 : 0;
        float x = motionEvent.getX(i);
        this.mDownX += x - this.mLastX;
        this.mDownY += motionEvent.getY(i) - motionEvent.getY(actionIndex);
        this.mLastX = x;
        this.mPointerId = motionEvent.getPointerId(i);
    }

    private void dragTo(float f) {
        float width;
        ViewGroup viewGroup = this.mTabRowRef.get();
        LiquidGlassHostLayout liquidGlassHostLayout = this.mHostRef.get();
        int iTabCount = tabCount(viewGroup);
        if (liquidGlassHostLayout == null) {
            width = tabWidth(viewGroup);
        } else {
            width = (((liquidGlassHostLayout.getWidth() - liquidGlassHostLayout.getPaddingLeft()) - liquidGlassHostLayout.getPaddingRight()) - (liquidGlassHostLayout.indicatorInset() * 2.0f)) / iTabCount;
        }
        if (viewGroup == null || width <= 0.0f) {
            return;
        }
        float f2 = f - this.mLastX;
        this.mLastX = f;
        float f3 = viewGroup.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? -1.0f : 1.0f;
        Spring spring = this.mValue;
        spring.animateTo(clamp(spring.target() + ((f3 * f2) / width), 0.0f, iTabCount - 1.0f));
        Spring spring2 = this.mDragOffset;
        spring2.snapTo(spring2.value() + f2);
        schedule();
    }

    private boolean overDroplet(MotionEvent motionEvent) {
        View view = this.mDropletRef.get();
        if (view == null || view.getVisibility() != View.VISIBLE) {
            return false;
        }
        float width = view.getWidth() * 0.5f;
        float height = view.getHeight() * 0.5f;
        float fAbs = Math.abs((motionEvent.getX() - view.getX()) - width) / view.getScaleX();
        float fAbs2 = Math.abs((motionEvent.getY() - view.getY()) - height) / view.getScaleY();
        float fMin = Math.min(width, height);
        float fMax = Math.max(0.0f, fAbs - (width - fMin));
        float fMax2 = Math.max(0.0f, fAbs2 - (height - fMin));
        return fMin > 0.0f && (fMax * fMax) + (fMax2 * fMax2) <= fMin * fMin;
    }

    private void press() {
        this.mReleasePending = false;
        this.mLastSampleMs = 0L;
        this.mPress.animateTo(1.0f);
        this.mScaleX.animateTo(PRESSED_SCALE);
        this.mScaleY.animateTo(PRESSED_SCALE);
    }

    private void release() {
        this.mDragOffset.animateTo(0.0f);
        this.mReleasePending = true;
        schedule();
    }

    private void maybeFinishRelease() {
        if (!this.mReleasePending || this.mDragging) {
            return;
        }
        if (Math.abs(this.mValue.value() - this.mValue.target()) > Math.max((tabCount(this.mTabRowRef.get()) - 1.0f) * SETTLE_FRACTION, 0.001f)) {
            return;
        }
        this.mReleasePending = false;
        this.mPress.animateTo(0.0f);
        this.mScaleX.animateTo(1.0f);
        this.mScaleY.animateTo(1.0f);
    }

    private void schedule() {
        if (this.mFrameScheduled) {
            return;
        }
        this.mFrameScheduled = true;
        this.mLastFrameNs = 0L;
        Choreographer.getInstance().postFrameCallback(new DropletDragController$$ExternalSyntheticLambda0(this));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void onFrame(long j) {
        this.mFrameScheduled = false;
        long j2 = this.mLastFrameNs;
        float f = j2 == 0 ? 0.016666668f : (j - j2) / 1.0E9f;
        this.mLastFrameNs = j;
        boolean zUpdate = this.mValue.update(f);
        sampleVelocity();
        boolean zUpdate2 = zUpdate | this.mVelocity.update(f) | this.mPress.update(f) | this.mScaleX.update(f) | this.mScaleY.update(f) | this.mDragOffset.update(f);
        apply();
        maybeFinishRelease();
        if ((zUpdate2 || (this.mPress.isRunning() || this.mScaleX.isRunning() || this.mScaleY.isRunning() || this.mValue.isRunning() || this.mVelocity.isRunning())) || this.mReleasePending || this.mDragging) {
            this.mFrameScheduled = true;
            Choreographer.getInstance().postFrameCallback(new DropletDragController$$ExternalSyntheticLambda0(this));
        }
    }

    private void sampleVelocity() {
        long jUptimeMillis = SystemClock.uptimeMillis();
        long j = this.mLastSampleMs;
        if (j == 0) {
            this.mLastSampleMs = jUptimeMillis;
            this.mLastSampleValue = this.mValue.value();
            return;
        }
        float f = jUptimeMillis - j;
        if (f < 8.0f) {
            return;
        }
        this.mVelocity.animateTo((((this.mValue.value() - this.mLastSampleValue) * 1000.0f) / f) / Math.max(1.0f, tabCount(this.mTabRowRef.get()) - 1.0f));
        this.mLastSampleMs = jUptimeMillis;
        this.mLastSampleValue = this.mValue.value();
    }

    private void apply() {
        View indicator = mDropletRef.get();
        ViewGroup tabRow = mTabRowRef.get();
        LiquidGlassHostLayout host = mHostRef.get();
        View pill = mPillRef.get();
        float press = clamp(mPress.value(), 0f, 1f);
        float width = host != null
                ? host.getWidth() - host.getPaddingLeft() - host.getPaddingRight()
                : pill != null ? pill.getWidth() : 0f;
        float scale = 1f;
        float offset = 0f;
        if (width > 0f) {
            float growth = LiquidGlassModule.app() == HostApp.WECHAT ? -12f : BAR_GROWTH_DP;
            scale += growth * mDensity * press / width;
            float drag = clamp(mDragOffset.value() / width, -1f, 1f);
            offset = mDensity * PANEL_OFFSET_DP * Math.signum(drag)
                    * EASE_OUT.getInterpolation(Math.abs(drag));
        }

        if (host != null) {
            host.setPillTransform(scale, offset);
            int count = TabBarBridge.tabCount(tabRow);
            boolean visible = indicator != null && indicator.getVisibility() == View.VISIBLE && count > 0;
            float position = clamp(mValue.value(), 0f, Math.max(0, count - 1));
            int highlight = hasIndicatorGesture() || mReleasePending
                    ? nearestTab(position, count) : mDestinationIndex;
            host.setTabHighlight(position, visible ? highlight : -1, visible ? press : 0f);
        }
        if (pill != null) {
            pill.setScaleX(scale);
            pill.setScaleY(scale);
            pill.setTranslationX(offset);
        }
        if (indicator == null || tabRow == null || TabBarBridge.tabCount(tabRow) == 0) return;

        float tabWidth = tabWidth(tabRow);
        if (tabWidth <= 0f) return;
        View firstTab = TabBarBridge.tabAt(tabRow, 0);
        if (firstTab == null) return;

        ViewGroup.LayoutParams params = indicator.getLayoutParams();
        float indicatorWidth = params != null && params.width > 0 ? params.width : indicator.getWidth();
        boolean rtl = tabRow.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        float x = originInHost(tabRow, firstTab, indicatorWidth) + mValue.value() * tabWidth * (rtl ? -1f : 1f);
        if (host != null) {
            int inset = host.indicatorInset();
            if (width >= 2 * inset + indicatorWidth) {
                float end = width - inset - indicatorWidth;
                int intervals = TabBarBridge.tabCount(tabRow) - 1;
                if (intervals > 0) {
                    float fraction = clamp(mValue.value() / intervals, 0f, 1f);
                    x = rtl ? end + (inset - end) * fraction : inset + (end - inset) * fraction;
                } else {
                    x = (width - indicatorWidth) * 0.5f;
                }
            }
        }
        indicator.setTranslationX(offset + x);
        float velocity = mVelocity.value() / 10f;
        float stretchX = clamp(0.75f * velocity, -0.2f, STRETCH_LIMIT);
        float stretchY = clamp(0.25f * velocity, -0.2f, STRETCH_LIMIT);
        indicator.setScaleX(mScaleX.value() / (1f - stretchX));
        indicator.setScaleY(mScaleY.value() * (1f - stretchY));
        if (indicator instanceof DropletPanel) {
            DropletPanel panel = (DropletPanel) indicator;
            panel.setProgress(press);
            panel.refresh();
        }
        if (pill instanceof LiquidGlassPanel) {
            float center = indicator.getLeft() + x + indicatorWidth * 0.5f - pill.getLeft();
            float pillCenter = pill.getWidth() * 0.5f;
            ((LiquidGlassPanel) pill).setInteraction(press, pillCenter + (center - pillCenter) / scale);
        }
    }

    static int nearestTab(float f, int i) {
        if (i > 0) {
            return Math.round(clamp(f, 0.0f, i - 1.0f));
        }
        return -1;
    }

    static float tabProximity(float f, int i) {
        return Math.max(0.0f, 1.0f - Math.abs(f - i));
    }

    private float originInHost(ViewGroup viewGroup, View view, float f) {
        float width = (view.getWidth() - f) * 0.5f;
        LiquidGlassHostLayout liquidGlassHostLayout = this.mHostRef.get();
        if ((liquidGlassHostLayout instanceof ViewGroup) && ViewGeom.positionIn(viewGroup, liquidGlassHostLayout, this.mPos)) {
            return ((this.mPos[0] + view.getLeft()) + width) - liquidGlassHostLayout.getPaddingLeft();
        }
        return viewGroup.getLeft() + view.getLeft() + width;
    }

    private static float tabWidth(ViewGroup viewGroup) {
        View viewTabAt;
        if (viewGroup == null || TabBarBridge.tabCount(viewGroup) == 0 || (viewTabAt = TabBarBridge.tabAt(viewGroup, 0)) == null) {
            return 0.0f;
        }
        return viewTabAt.getWidth();
    }

    private static int tabCount(ViewGroup viewGroup) {
        return Math.max(1, TabBarBridge.tabCount(viewGroup));
    }
}
