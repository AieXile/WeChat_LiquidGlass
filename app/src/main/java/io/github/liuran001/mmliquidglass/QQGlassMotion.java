package io.github.liuran001.mmliquidglass;

import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import java.util.ArrayList;

// One spring per capsule. Observe the event before native dispatch, never
// consume it or install a listener on QQ's buttons.
final class QQGlassMotion {
    private final ViewGroup bar;
    private final float dp;
    private final boolean toolbar;
    private final GlassButtonInteraction fx = new GlassButtonInteraction();
    private final float[] transform = new float[4];
    private final int[] pos = new int[2];
    private final ArrayList<Target> targets = new ArrayList<>(3);
    final RectF base = new RectF(), glass = new RectF();
    final float[] light = new float[2];
    private boolean tracking;
    private long lastFrame;

    QQGlassMotion(ViewGroup bar, float dp, boolean toolbar) {
        this.bar = bar;
        this.dp = dp;
        this.toolbar = toolbar;
    }

    void touch(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_POINTER_DOWN) {
            if (tracking) reset();
            return;
        }
        if (action == MotionEvent.ACTION_DOWN) {
            if (tracking) reset();
            if (base.isEmpty() || !bar.isShown()) return;
            bar.getLocationOnScreen(pos);
            float x = event.getRawX() - pos[0], y = event.getRawY() - pos[1];
            if (!base.contains(x, y)) return;
            clearTargets();
            for (int i = 0; i < bar.getChildCount(); i++) {
                View child = bar.getChildAt(i);
                if (child.getVisibility() != View.VISIBLE || child.getAlpha() <= 0
                        || child.getWidth() == 0 || child.getHeight() == 0) continue;
                if (child instanceof EditText) {
                    if (child.getLeft() <= x && x < child.getRight()) return;
                    continue;
                }
                float cx = child.getX() + child.getWidth() * .5f;
                if (!base.contains(cx, base.centerY())) continue;
                if (toolbar && (x < child.getX() || x >= child.getX() + child.getWidth())) continue;
                targets.add(new Target(child));
            }
            tracking = true;
        }
        if (!tracking) return;
        fx.onMotionEvent(event, base, bar);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) tracking = false;
        bar.postInvalidateOnAnimation();
    }

    boolean update(RectF bounds) {
        boolean changed = !base.equals(bounds);
        base.set(bounds);
        if (!fx.isActive()) {
            if (lastFrame != 0) {
                reset();
                changed = true;
            }
            glass.set(base);
            return changed;
        }
        if (bounds.isEmpty() || !bar.hasWindowFocus()) {
            reset();
            return true;
        }
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? .016f : Math.min(.05f, (now - lastFrame) * 1e-9f);
        lastFrame = now;
        boolean running = fx.step(dt);
        fx.computeTransform(base, dp, glass, transform, light);
        // The QQ shortcut strip is almost screen wide. Bound its horizontal
        // growth and give the selected glyph the full spring response.
        float margin = Math.min(dp, Math.min(bar.getWidth(), bar.getHeight()) * .05f);
        float hw = Math.min(Math.min(glass.width() * .5f, base.width() * .5f + 4 * dp),
                bar.getWidth() * .5f - margin);
        float hh = Math.min(glass.height() * .5f, bar.getHeight() * .5f - margin);
        float cx = Math.max(hw + margin, Math.min(bar.getWidth() - margin - hw, glass.centerX()));
        float cy = Math.max(hh + margin, Math.min(bar.getHeight() - margin - hh, glass.centerY()));
        glass.set(cx - hw, cy - hh, cx + hw, cy + hh);
        for (Target target : targets) {
            float dx = cx - base.centerX(), dy = cy - base.centerY();
            if (toolbar) {
                dx = Math.max(-8 * dp, Math.min(8 * dp, transform[0]));
                dy = Math.max(-4 * dp, Math.min(4 * dp, transform[1]));
            }
            target.move(dx, dy, transform[2], transform[3]);
        }
        if (running) bar.postInvalidateOnAnimation();
        else reset();
        return true;
    }

    float glow() { return fx.glowAmount(); }

    boolean moving() { return lastFrame != 0 || fx.isActive(); }

    void reset() {
        fx.reset();
        tracking = false;
        lastFrame = 0;
        glass.set(base);
        clearTargets();
        bar.invalidate();
    }

    private void clearTargets() {
        for (Target target : targets) target.apply(0, 0, 1, 1);
        targets.clear();
    }

    private final class Target {
        final View view;
        final float x, y, sx, sy;
        final RectF ink = new RectF();
        final boolean send;

        Target(View view) {
            this.view = view;
            x = view.getTranslationX();
            y = view.getTranslationY();
            sx = view.getScaleX();
            sy = view.getScaleY();
            send = view.getOutlineProvider() instanceof QQSendButton;
            ink.set(0, 0, view.getWidth(), view.getHeight());
            if (send) {
                int d = Math.min(view.getWidth(), view.getHeight());
                int left = (view.getWidth() - d) / 2, top = (view.getHeight() - d) / 2;
                ink.set(left, top, left + d, top + d);
            } else if (view instanceof ImageView) {
                ImageView image = (ImageView) view;
                if (image.getDrawable() != null && !image.getDrawable().getBounds().isEmpty()) {
                    ink.set(image.getDrawable().getBounds());
                    image.getImageMatrix().mapRect(ink);
                    ink.offset(image.getPaddingLeft(), image.getPaddingTop());
                }
            }
        }

        void move(float dx, float dy, float scaleX, float scaleY) {
            float left = 0, top = 0, right = bar.getWidth(), bottom = bar.getHeight();
            if (bar.getClipToPadding()) {
                left += bar.getPaddingLeft();
                top += bar.getPaddingTop();
                right -= bar.getPaddingRight();
                bottom -= bar.getPaddingBottom();
            }
            if (send) {
                // A round send button shares the end cap. Keep a visible gap
                // even when the finger moves vertically past the editor.
                left = Math.max(left, glass.left + dp);
                right = Math.min(right, glass.right - dp);
                top = Math.max(top, glass.top + dp);
                bottom = Math.min(bottom, glass.bottom - dp);
            }
            if (right <= left || bottom <= top || ink.isEmpty() || sx <= 0 || sy <= 0) return;
            scaleX = Math.min(scaleX, (right - left) / (ink.width() * sx));
            scaleY = Math.min(scaleY, (bottom - top) / (ink.height() * sy));
            if (send) scaleX = scaleY = Math.min(scaleX, scaleY);
            float px = view.getPivotX(), py = view.getPivotY();
            float ax = view.getLeft() + x + px, ay = view.getTop() + y + py;
            dx = QQChatLayout.limitDrag(dx, ax + (ink.left - px) * sx * scaleX,
                    ax + (ink.right - px) * sx * scaleX, left, right);
            dy = QQChatLayout.limitDrag(dy, ay + (ink.top - py) * sy * scaleY,
                    ay + (ink.bottom - py) * sy * scaleY, top, bottom);
            apply(dx, dy, scaleX, scaleY);
        }

        void apply(float dx, float dy, float scaleX, float scaleY) {
            view.setTranslationX(x + dx);
            view.setTranslationY(y + dy);
            view.setScaleX(sx * scaleX);
            view.setScaleY(sy * scaleY);
        }
    }
}
