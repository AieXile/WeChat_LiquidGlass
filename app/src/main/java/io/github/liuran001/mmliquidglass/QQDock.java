package io.github.liuran001.mmliquidglass;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RecordingCanvas;
import android.graphics.RectF;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.RoundedCorner;

// The editor and shortcuts live in different branches. Use their actual window
// positions to draw one material behind them, sampled only over the bottom strip.
final class QQDock extends Drawable {
    private final ViewGroup host, tools, messages;
    private final View row, editor, wallpaper;
    private final QQSendButton send;
    private final QQChatLayout<View> views;
    private final InlineTool effect = new InlineTool(), expand = new InlineTool();
    private final float dp;
    private final int pad;
    private final KyantGlassRenderer renderer;
    private final Spring focus = new Spring(.9f, 320f, .002f, 0);
    private final RectF body = new RectF(), next = new RectF(), field = new RectF();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] origin = new int[2], pos = new int[2], anchor = new int[2];
    private final GlassButtonInteraction touch = new GlassButtonInteraction();
    private final RectF touchBounds = new RectF();
    private View pressed, first;
    private float baseX, baseY, appliedX, appliedY;
    private int width, height, rowHeight, scroll, lastX, lastY, left, top;
    private int startPadding, endPadding, inset, bottomPadding, toolHeight, lift;
    private float radius;
    private boolean dark, failed, reported, joined;
    private RenderNode raw;
    private Shader sheen;
    private long lastFrame;

    QQDock(ViewGroup host, QQChatLayout<View> views, QQChatShadows shadows) {
        this.host = host;
        this.views = views;
        row = views.row;
        editor = views.editor;
        tools = (ViewGroup) views.tools;
        wallpaper = views.wallpaper;
        messages = (ViewGroup) views.messages;
        dp = row.getResources().getDisplayMetrics().density;
        pad = Math.round(20 * dp);
        renderer = new KyantGlassRenderer(dp, false);
        send = new QQSendButton(views.send, row, dp);
        if (tools != null) {
            startPadding = tools.getPaddingStart();
            endPadding = tools.getPaddingEnd();
            bottomPadding = tools.getPaddingBottom();
            toolHeight = tools.getLayoutParams().height;
        }
        if (Build.VERSION.SDK_INT >= 31 && shadows != null) shadows.add(host, body, false);
    }

    void update(boolean night) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? .016f : Math.min(.05f, (now - lastFrame) * 1e-9f);
        lastFrame = now;
        host.getLocationInWindow(origin);
        row.getLocationInWindow(anchor);
        int w = row.getWidth(), h = row.getHeight();
        int total = h;
        int corner = 0, gap = 0;
        if (tools != null && tools.isShown() && tools.getAlpha() > 0) {
            tools.getLocationInWindow(pos);
            if (tools.getPaddingBottom() != bottomPadding + lift) bottomPadding = tools.getPaddingBottom();
            int currentHeight = tools.getLayoutParams().height;
            if (currentHeight != toolHeight + lift) toolHeight = currentHeight;
            int nav = 0;
            gap = host.getRootView().getHeight() - pos[1] - tools.getHeight() + bottomPadding;
            if (Build.VERSION.SDK_INT >= 31) {
                WindowInsets insets = host.getRootWindowInsets();
                if (insets != null && !insets.isVisible(WindowInsets.Type.ime())) {
                    RoundedCorner l = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT);
                    RoundedCorner r = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT);
                    corner = Math.max(l == null ? 0 : l.getRadius(), r == null ? 0 : r.getRadius());
                    nav = insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
                }
            }
            total = QQChatLayout.dockHeight(h, pos[1] - anchor[1], tools.getHeight(),
                    tools.getPaddingBottom(), dp);
            int extra = total > h && toolHeight > 0 ? QQChatLayout.extraBottom(dp, corner, gap, nav) : 0;
            // This frame still uses the measured height and original positions.
            gap += tools.getPaddingBottom() - bottomPadding;
            spaceTools(extra);
        } else if (tools != null && lift > 0) spaceTools(0);
        joined = total > h;
        left = anchor[0] - origin[0];
        top = anchor[1] - origin[1];
        float side = Math.min(QQChatLayout.SIDE_DP * dp, w * .08f);
        float bottom = joined ? 0 : -dp;
        next.set(left + side, top + dp, left + w - side, top + total + bottom);
        boolean resized = width != w || height != total || rowHeight != h || dark != night;
        float nextRadius = QQChatLayout.dockRadius(next.height(), dp, joined ? corner : 0, gap);
        boolean changed = resized || !body.equals(next) || radius != nextRadius;
        radius = nextRadius;
        body.set(next);
        send.update(night, dt, views.effect != null && views.effect.isShown(), radius);
        positionInlineTools();
        if (resized) {
            width = w;
            height = total;
            rowHeight = h;
            dark = night;
            sheen = new LinearGradient(0, 0, 0, Math.max(1, height),
                    night ? 0x303b4354 : 0x57ffffff, night ? 0x50131a26 : 0x2cd0daea,
                    Shader.TileMode.CLAMP);
        }
        focus.animateTo(editor.hasFocus() ? 1 : 0);
        changed |= focus.isRunning();
        if (focus.update(dt)) host.postInvalidateOnAnimation();
        changed |= animateTool(dt);
        if (Build.VERSION.SDK_INT >= 31 && host.isHardwareAccelerated() && !failed) {
            View child = messages.getChildAt(0);
            if (child != null) child.getLocationInWindow(pos);
            int y = child == null ? 0 : pos[1];
            if (resized || raw == null || !raw.hasDisplayList() || lastX != anchor[0]
                    || lastY != anchor[1] || first != child || scroll != y || messages.isDirty()
                    || (wallpaper != null && wallpaper.isDirty())) {
                first = child;
                scroll = y;
                lastX = anchor[0];
                lastY = anchor[1];
                try {
                    record();
                } catch (RuntimeException | LinkageError e) {
                    failed = true;
                    raw = null;
                    LiquidGlassModule.logErr("QQ dock using translucent fallback", e);
                }
                changed = true;
            }
        }
        if (changed) invalidateSelf();
    }

    private void positionInlineTools() {
        View button = views.send;
        if (button.getParent() != row || button.getBackground() != send || !button.isShown()) {
            effect.restore();
            expand.restore();
            return;
        }
        float x = button.getX() + button.getWidth() * .5f;
        View a = views.effect;
        if (a != null && a.isShown() && a.getWidth() > 0) {
            boolean rtl = row.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            effect.place(a, QQChatLayout.effectCenter(x, button.getWidth() * button.getScaleX(), a.getWidth(), dp, rtl),
                    button.getY() + button.getHeight() * .5f);
        } else effect.restore();
        View more = views.expand;
        if (more != null && more.isShown() && more.getHeight() > 0) {
            expand.place(more, x, QQChatLayout.expandCenterY(row.getHeight(), more.getHeight(), dp));
        } else expand.restore();
    }

    private static final class InlineTool {
        private View view;
        private float baseX, baseY, appliedX, appliedY;

        void place(View target, float x, float y) {
            if (view != target) {
                restore();
                view = target;
                baseX = appliedX = view.getTranslationX();
                baseY = appliedY = view.getTranslationY();
            }
            if (view.getTranslationX() != appliedX) baseX = view.getTranslationX();
            if (view.getTranslationY() != appliedY) baseY = view.getTranslationY();
            appliedX = Math.round(x - view.getWidth() * .5f) - view.getLeft();
            appliedY = Math.round(y - view.getHeight() * .5f) - view.getTop();
            if (view.getTranslationX() != appliedX) view.setTranslationX(appliedX);
            if (view.getTranslationY() != appliedY) view.setTranslationY(appliedY);
        }

        void restore() {
            if (view == null) return;
            if (view.getTranslationX() == appliedX) view.setTranslationX(baseX);
            if (view.getTranslationY() == appliedY) view.setTranslationY(baseY);
            view = null;
        }
    }

    // Keep QQ's own inset separate from our small corner adjustment so
    // repeated layout and keyboard transitions never accumulate padding.
    private void spaceTools(int extra) {
        int count = 0;
        for (int i = 0; i < tools.getChildCount(); i++) {
            if (tools.getChildAt(i).getVisibility() == View.VISIBLE) count++;
        }
        int desired = Math.round(QQChatLayout.toolInset(tools.getWidth(), count, dp));
        if (tools.getPaddingStart() != startPadding + inset || tools.getPaddingEnd() != endPadding + inset) {
            startPadding = tools.getPaddingStart();
            endPadding = tools.getPaddingEnd();
            inset = 0;
        }
        ViewGroup.LayoutParams lp = tools.getLayoutParams();
        // Increase the measured strip by exactly the new padding. QQ then
        // anchors the input, group shortcuts and list above it as one unit.
        if (lp.height != toolHeight + extra) {
            lp.height = toolHeight + extra;
            tools.requestLayout();
        }
        if (desired == inset && tools.getPaddingBottom() == bottomPadding + extra && lift == extra) return;
        inset = desired;
        lift = extra;
        tools.setPaddingRelative(startPadding + inset, tools.getPaddingTop(),
                endPadding + inset, bottomPadding + lift);
    }

    float radius() { return radius; }

    void touch(MotionEvent event) {
        if (!joined || tools == null) return;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_POINTER_DOWN) {
            releaseTool();
            return;
        }
        if (action == MotionEvent.ACTION_DOWN) {
            releaseTool();
            tools.getLocationOnScreen(pos);
            float x = event.getRawX() - pos[0], y = event.getRawY() - pos[1];
            for (int i = 0; i < tools.getChildCount(); i++) {
                View child = tools.getChildAt(i);
                if (child.getVisibility() != View.VISIBLE || !child.isEnabled()) continue;
                touchBounds.set(child.getX(), child.getY(), child.getX() + child.getWidth(),
                        child.getY() + child.getHeight());
                if (!touchBounds.contains(x, y)) continue;
                pressed = child;
                baseX = appliedX = child.getTranslationX();
                baseY = appliedY = child.getTranslationY();
                break;
            }
        }
        if (pressed == null) return;
        touch.onMotionEvent(event, touchBounds, tools);
        host.postInvalidateOnAnimation();
    }

    private boolean animateTool(float dt) {
        if (pressed == null) return false;
        if (!joined || !host.hasWindowFocus() || pressed.getParent() != tools || !touch.step(dt)) {
            releaseTool();
            return true;
        }
        appliedX = baseX + Math.max(-4 * dp, Math.min(4 * dp, .06f * touch.currentDx()));
        appliedY = baseY + Math.max(-2 * dp, Math.min(2 * dp, .05f * touch.currentDy()));
        pressed.setTranslationX(appliedX);
        pressed.setTranslationY(appliedY);
        host.postInvalidateOnAnimation();
        return true;
    }

    private void releaseTool() {
        if (pressed == null) return;
        touch.reset();
        if (pressed.getTranslationX() == appliedX) pressed.setTranslationX(baseX);
        if (pressed.getTranslationY() == appliedY) pressed.setTranslationY(baseY);
        pressed = null;
        invalidateSelf();
    }

    @androidx.annotation.RequiresApi(31)
    private void record() {
        if (raw == null) raw = new RenderNode("QQ composer backdrop");
        int w = width + 2 * pad, h = height + 2 * pad;
        raw.setPosition(0, 0, w, h);
        RecordingCanvas c = raw.beginRecording(w, h);
        try {
            c.drawColor(dark ? 0xff1d212a : 0xffedeef2);
            c.translate(pad, pad);
            if (wallpaper != null && wallpaper.isShown()) sample(c, wallpaper);
            if (messages.isShown()) {
                for (int i = 0; i < messages.getChildCount(); i++) {
                    View item = messages.getChildAt(i);
                    if (item.getVisibility() == View.VISIBLE && item.getAlpha() > 0) sample(c, item);
                }
            }
        } finally {
            raw.endRecording();
        }
    }

    private void sample(Canvas c, View source) {
        source.getLocationInWindow(pos);
        int y = pos[1] - anchor[1];
        if (y >= height + pad || y + source.getHeight() <= -pad) return;
        int save = c.save();
        try {
            c.translate(pos[0] - anchor[0], y);
            source.draw(c);
        } finally {
            c.restoreToCount(save);
        }
    }

    @Override public void draw(Canvas c) {
        if (body.isEmpty() || width <= 0 || height <= 0) return;
        int save = c.save();
        try {
            c.translate(left, top);
            next.set(body);
            next.offset(-left, -top);
            renderer.draw(c, 0, KyantGlassRenderer.BAR, raw, pad, next, radius, dark, 0, null, 0);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xffffffff);
            paint.setShader(sheen);
            c.drawRoundRect(next, radius, radius, paint);
            paint.setShader(null);
            float inset = QQChatLayout.RIM_DP * dp;
            field.set(next.left + inset, next.top + inset, next.right - inset, rowHeight - dp - inset);
            if (!field.isEmpty()) {
                float spread = QQChatLayout.fieldSpread(radius, field.height(), dp);
                field.inset(spread, 0);
                float ry = Math.max(0, Math.min(radius - inset, field.height() * .5f));
                float rx = ry + spread;
                paint.setColor(dark ? 0x8a0c1017 : 0x82ffffff);
                c.drawRoundRect(field, rx, ry, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1, dp * .65f));
                paint.setColor(dark ? 0x30ffffff : 0x12234676);
                c.drawRoundRect(field, rx, ry, paint);
                if (focus.value() > .001f) {
                    paint.setColor(dark ? 0xff72caff : 0xff2888ea);
                    paint.setAlpha(Math.round(112 * focus.value()));
                    c.drawRoundRect(field, rx, ry, paint);
                }
            }
            if (pressed != null && joined) {
                tools.getLocationInWindow(pos);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(dark ? 0xffa3cdff : 0xff3186ed);
                paint.setAlpha(Math.round(45 * touch.glowAmount()));
                c.drawCircle(pos[0] - anchor[0] + pressed.getX() + pressed.getWidth() / 2f,
                        pos[1] - anchor[1] + pressed.getY() + pressed.getHeight() / 2f,
                        (12 + 5 * touch.glowAmount()) * dp, paint);
            }
            if (!reported) {
                reported = true;
                row.post(() -> HostDiagnostics.record(row, DiagnosticEvent.QQ_CHAT_DRAW));
                if (joined) tools.post(() -> HostDiagnostics.record(tools, DiagnosticEvent.QQ_TOOLS_DRAW));
            }
        } finally {
            c.restoreToCount(save);
        }
    }

    void restore() {
        releaseTool();
        effect.restore();
        expand.restore();
        send.restore();
        if (tools != null && (inset > 0 || lift > 0)) {
            ViewGroup.LayoutParams lp = tools.getLayoutParams();
            if (lift > 0 && lp.height == toolHeight + lift) {
                lp.height = toolHeight;
                tools.requestLayout();
            }
            boolean sides = tools.getPaddingStart() == startPadding + inset && tools.getPaddingEnd() == endPadding + inset;
            int b = tools.getPaddingBottom();
            tools.setPaddingRelative(sides ? startPadding : tools.getPaddingStart(), tools.getPaddingTop(),
                    sides ? endPadding : tools.getPaddingEnd(), b == bottomPadding + lift ? bottomPadding : b);
        }
        if (Build.VERSION.SDK_INT >= 31 && raw != null) raw.discardDisplayList();
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
