package io.github.liuran001.mmliquidglass;

import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.TouchDelegate;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.List;

/**
 * Tracks press and drag gestures for a glass control, reproducing AndroidLiquidGlass
 * spring-driven press swell, directional lean/stretch, and touch-light hotspot state,
 * plus a multi-target TouchDelegate so shifted visual glass rects stay 100% clickable.
 */
final class GlassButtonInteraction {
    private static final float PRESS_DAMPING = 0.72f;
    private static final float PRESS_STIFFNESS = 780.0f;
    private static final float RELEASE_DAMPING = 0.5f;
    private static final float RELEASE_STIFFNESS = 300.0f;
    // Matches Kyant0/AndroidLiquidGlass LiquidButton.kt (maxOffset = minDimension, initialDerivative = 0.05f).
    private static final float DRAG_RESPONSE = 0.05f;
    private static final float MAX_REACH_FRACTION = 1.0f;
    private static final float DRAG_SCALE_DP = 4.0f;
    private static final float MIN_RELATIVE_STRETCH = 0.0f;
    private static final float SQUASH_FACTOR = 0.0f;

    final Spring press = new Spring(PRESS_DAMPING, PRESS_STIFFNESS, 0.001f, 0.0f);
    final Spring offsetX = new Spring(RELEASE_DAMPING, RELEASE_STIFFNESS, 0.25f, 0.0f);
    final Spring offsetY = new Spring(RELEASE_DAMPING, RELEASE_STIFFNESS, 0.25f, 0.0f);

    private boolean tracking;
    private int activePointerId = -1;
    private float downRawX;
    private float downRawY;
    private float downLocalX;
    private float downLocalY;
    private float liveDx;
    private float liveDy;

    void reset() {
        this.tracking = false;
        this.activePointerId = -1;
        this.liveDx = 0.0f;
        this.liveDy = 0.0f;
        this.press.snapTo(0.0f);
        this.offsetX.snapTo(0.0f);
        this.offsetY.snapTo(0.0f);
    }

    boolean isActive() {
        return this.tracking
                || this.press.isRunning()
                || this.offsetX.isRunning()
                || this.offsetY.isRunning()
                || this.press.value() > 0.001f
                || Math.abs(this.offsetX.value()) > 0.25f
                || Math.abs(this.offsetY.value()) > 0.25f;
    }

    boolean step(float dtSec) {
        boolean running = false;
        running |= this.press.update(dtSec);
        if (!this.tracking) {
            running |= this.offsetX.update(dtSec);
            running |= this.offsetY.update(dtSec);
        }
        return running || this.tracking;
    }

    void onMotionEvent(MotionEvent event, RectF visualRect, View row) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            int idx = event.getActionIndex();
            this.activePointerId = event.getPointerId(idx);
            this.downRawX = event.getRawX();
            this.downRawY = event.getRawY();
            if (visualRect != null && !visualRect.isEmpty()) {
                int[] rowLoc = new int[2];
                row.getLocationOnScreen(rowLoc);
                this.downLocalX = clamp(this.downRawX - rowLoc[0] - visualRect.left, 0.0f, visualRect.width());
                this.downLocalY = clamp(this.downRawY - rowLoc[1] - visualRect.top, 0.0f, visualRect.height());
            } else {
                this.downLocalX = 0.0f;
                this.downLocalY = 0.0f;
            }
            this.liveDx = 0.0f;
            this.liveDy = 0.0f;
            this.tracking = true;
            this.offsetX.snapTo(this.offsetX.value());
            this.offsetY.snapTo(this.offsetY.value());
            // Establish a visible neck even when DOWN and UP land in the same frame.
            if (press.value() < .42f) press.snapTo(.42f);
            this.press.animateTo(1.0f);
            return;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (!this.tracking) return;
            this.liveDx = event.getRawX() - this.downRawX;
            this.liveDy = event.getRawY() - this.downRawY;
            return;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (!this.tracking) return;
            this.tracking = false;
            this.activePointerId = -1;
            this.offsetX.snapTo(this.liveDx);
            this.offsetY.snapTo(this.liveDy);
            this.offsetX.animateTo(0.0f);
            this.offsetY.animateTo(0.0f);
            this.press.animateTo(0.0f);
        }
    }

    float currentDx() {
        return this.tracking ? this.liveDx : this.offsetX.value();
    }

    float currentDy() {
        return this.tracking ? this.liveDy : this.offsetY.value();
    }

    float dragReach(float density) {
        return ComposerMorph.dragReach(currentDx(), currentDy(), density);
    }

    float glowAmount() {
        return clamp(this.press.value(), 0.0f, 1.0f);
    }

    void computeTransform(RectF baseRect, float density, RectF outRect, float[] outLeanAndScale, float[] outLitPointInRow) {
        float w = baseRect.width();
        float h = baseRect.height();
        if (w <= 0.0f || h <= 0.0f) {
            outRect.set(baseRect);
            if (outLeanAndScale != null) {
                outLeanAndScale[0] = 0.0f;
                outLeanAndScale[1] = 0.0f;
                outLeanAndScale[2] = 1.0f;
                outLeanAndScale[3] = 1.0f;
            }
            if (outLitPointInRow != null) {
                outLitPointInRow[0] = baseRect.centerX();
                outLitPointInRow[1] = baseRect.centerY();
            }
            return;
        }

        float minDim = Math.min(w, h);
        float maxDim = Math.max(w, h);
        float dx = currentDx();
        float dy = currentDy();
        float p = this.press.value();

        float maxOffset = minDim * MAX_REACH_FRACTION;
        float leanX = maxOffset > 0.0f ? maxOffset * (float) Math.tanh(DRAG_RESPONSE * dx / maxOffset) : 0.0f;
        float leanY = maxOffset > 0.0f ? maxOffset * (float) Math.tanh(DRAG_RESPONSE * dy / maxOffset) : 0.0f;

        float growth = Math.max(DRAG_SCALE_DP * density, minDim * MIN_RELATIVE_STRETCH);
        float baseScale = 1.0f + (growth / h) * p;
        float maxDragScale = growth / h;

        float dist = (float) Math.hypot(dx, dy);
        float alongX = dist > 0.0f ? (dx * dx) / dist : 0.0f;
        float alongY = dist > 0.0f ? (dy * dy) / dist : 0.0f;
        float stretchX = dist > 0.0f
                ? maxDragScale * Math.abs((dx / dist) * dx / maxDim) * Math.min(1.0f, w / h)
                : 0.0f;
        float stretchY = dist > 0.0f
                ? maxDragScale * Math.abs((dy / dist) * dy / maxDim) * Math.min(1.0f, h / w)
                : 0.0f;

        float scaleX = clamp(baseScale + stretchX - stretchY * SQUASH_FACTOR, 0.90f, 1.28f);
        float scaleY = clamp(baseScale + stretchY - stretchX * SQUASH_FACTOR, 0.90f, 1.28f);

        float cx = baseRect.centerX() + leanX;
        float cy = baseRect.centerY() + leanY;
        float hw = w * 0.5f * scaleX;
        float hh = h * 0.5f * scaleY;
        outRect.set(cx - hw, cy - hh, cx + hw, cy + hh);

        if (outLeanAndScale != null) {
            outLeanAndScale[0] = leanX;
            outLeanAndScale[1] = leanY;
            outLeanAndScale[2] = scaleX;
            outLeanAndScale[3] = scaleY;
        }
        if (outLitPointInRow != null) {
            float localX = clamp(this.downLocalX + dx, 0.0f, w) * scaleX;
            float localY = clamp(this.downLocalY + dy, 0.0f, h) * scaleY;
            outLitPointInRow[0] = outRect.left + localX;
            outLitPointInRow[1] = outRect.top + localY;
        }
    }

    private static float clamp(float v, float min, float max) {
        return v < min ? min : (v > max ? max : v);
    }

    /**
     * Routes touches falling in any registered visual glass rect on the host row directly
     * to its underlying WeChat button View, solving clipped parent hit-boxes.
     */
    static final class MultiTouchDelegate extends TouchDelegate {
        private static final class Entry {
            final View target;
            final Rect hitRect = new Rect();
            final Rect slopRect = new Rect();

            Entry(View target) {
                this.target = target;
            }
        }

        private final List<Entry> entries = new ArrayList<>(4);
        private final TouchDelegate fallback;
        private final int slop;
        private Entry active;

        MultiTouchDelegate(ViewGroup host, TouchDelegate fallback) {
            super(new Rect(), host);
            this.fallback = fallback;
            this.slop = ViewConfiguration.get(host.getContext()).getScaledTouchSlop() * 2;
        }

        TouchDelegate getFallback() {
            return this.fallback;
        }

        void setTarget(View target, RectF rect, float extraPadPx) {
            if (target == null || rect == null || rect.isEmpty()) return;
            Entry entry = null;
            for (int i = 0; i < this.entries.size(); i++) {
                if (this.entries.get(i).target == target) {
                    entry = this.entries.get(i);
                    break;
                }
            }
            if (entry == null) {
                entry = new Entry(target);
                this.entries.add(entry);
            }
            entry.hitRect.set(
                    Math.round(rect.left - extraPadPx),
                    Math.round(rect.top - extraPadPx),
                    Math.round(rect.right + extraPadPx),
                    Math.round(rect.bottom + extraPadPx));
            entry.slopRect.set(entry.hitRect);
            entry.slopRect.inset(-this.slop, -this.slop);
        }

        void clearTarget(View target) {
            for (int i = this.entries.size() - 1; i >= 0; i--) {
                if (this.entries.get(i).target == target) {
                    this.entries.remove(i);
                }
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int x = (int) event.getX();
            int y = (int) event.getY();
            boolean sendToDelegate = false;
            boolean hit = true;
            Entry targetEntry = null;

            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    this.active = null;
                    for (int i = 0; i < this.entries.size(); i++) {
                        Entry e = this.entries.get(i);
                        if (e.target.isShown() && e.target.isEnabled() && e.hitRect.contains(x, y)) {
                            this.active = e;
                            targetEntry = e;
                            sendToDelegate = true;
                            break;
                        }
                    }
                    break;
                case MotionEvent.ACTION_MOVE:
                case MotionEvent.ACTION_UP:
                    targetEntry = this.active;
                    if (targetEntry != null) {
                        sendToDelegate = true;
                        if (!targetEntry.slopRect.contains(x, y)) {
                            hit = false;
                        }
                        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                            this.active = null;
                        }
                    }
                    break;
                case MotionEvent.ACTION_CANCEL:
                    targetEntry = this.active;
                    this.active = null;
                    if (targetEntry != null) {
                        sendToDelegate = true;
                        hit = false;
                    }
                    break;
                default:
                    break;
            }

            if (sendToDelegate && targetEntry != null) {
                View target = targetEntry.target;
                if (hit) {
                    event.setLocation(target.getWidth() * 0.5f, target.getHeight() * 0.5f);
                } else {
                    float off = -this.slop * 2.0f;
                    event.setLocation(off, off);
                }
                return target.dispatchTouchEvent(event);
            }
            return this.fallback != null && this.fallback.onTouchEvent(event);
        }
    }
}
