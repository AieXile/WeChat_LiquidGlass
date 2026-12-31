package io.github.liuran001.mmliquidglass;

import android.animation.ValueAnimator;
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
    private final QQReply reply;
    private final QQInputSpacing spacing;
    private final QQChatLayout<View> views;
    private final InlineTool effect = new InlineTool(), expand = new InlineTool();
    private final float dp;
    private final int pad;
    private final KyantGlassRenderer renderer;
    private final Spring focus = new Spring(.9f, 320f, .002f, 0);
    private final QQChatLayout.DockMotion motion = new QQChatLayout.DockMotion();
    private final RectF body = new RectF(), next = new RectF();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] origin = new int[2], pos = new int[2], anchor = new int[2];
    private final GlassButtonInteraction touch = new GlassButtonInteraction();
    private final RectF touchBounds = new RectF();
    private View pressed, first;
    private float baseX, baseY, appliedX, appliedY;
    private int width, height, rowHeight, scroll, lastX, lastY, left, top;
    private int startPadding, endPadding, inset, accent;
    private float radius;
    private boolean dark, failed, reported, toolsReported, joined;
    private int lastState = -1;
    private RenderNode raw;
    private Shader sheen, divider;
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
        // A mute notice owns its own hit targets. Only draw the backdrop.
        send = editor == null ? null : new QQSendButton(views.send, row, dp);
        reply = editor == null ? null : new QQReply((android.widget.EditText) editor);
        spacing = editor == null ? null : new QQInputSpacing(editor, views.send, dp);
        if (tools != null) {
            startPadding = tools.getPaddingStart();
            endPadding = tools.getPaddingEnd();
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
        if (tools != null && tools.isShown() && tools.getAlpha() > 0) {
            tools.getLocationInWindow(pos);
            total = QQChatLayout.dockHeight(h, pos[1] - anchor[1], tools.getHeight(),
                    tools.getPaddingBottom(), dp);
            spaceTools();
        }
        joined = total > h;
        boolean sendVisible = views.send != null && views.send.isShown();
        boolean focusedEditor = editor != null && editor.hasFocus();
        int state = (joined ? 1 : 0) | (tools == null ? 2 : !tools.isShown() ? 4 : 0)
                | (sendVisible ? 8 : 0) | (focusedEditor ? 16 : 0) | (night ? 32 : 0)
                | (failed ? 64 : 0) | (views.noticeList != null && views.noticeList.isShown() ? 128 : 0);
        if (state != lastState && w > 0 && h > 0) {
            lastState = state;
            HostDiagnostics.record(row, DiagnosticEvent.QQ_DOCK, views.page + (editor == null ? "禁言" : joined ? "双排" : "未合并")
                    + " 输入高=" + h + " 工具栏=" + (tools == null ? "缺失"
                    : !tools.isShown() || tools.getAlpha() <= 0 ? "隐藏"
                    : tools.getVisibility() + "/" + tools.getHeight() + " 偏移=" + (pos[1] - anchor[1]))
                    + " 发送可见=" + sendVisible + " 焦点=" + focusedEditor
                    + " 夜间=" + night + " 降级=" + failed + " " + QQChatMode.status());
        }
        left = anchor[0] - origin[0];
        top = anchor[1] - origin[1];
        View root = host.getRootView();
        int gap = root.getHeight() - anchor[1] - total;
        int corner = joined && anchor[0] == 0 && w == root.getWidth() ? screenCorner() : 0;
        float targetSide = Math.min(QQChatLayout.dockSide(dp, corner, gap), w * .08f);
        float glassHeight = total - (joined ? dp : 2 * dp);
        float glassTop = top + dp;
        if (editor == null) {
            glassHeight = Math.min(glassHeight, Math.max(54 * dp, views.muteLabel.getHeight() + 24 * dp));
            glassTop = top + (total - glassHeight) * .5f;
        }
        float targetRadius = Math.min(w * .5f - targetSide,
                QQChatLayout.dockRadius(glassHeight, dp, corner, gap));
        boolean animate = ValueAnimator.areAnimatorsEnabled();
        boolean moving = motion.update(now, targetSide, targetRadius, animate && width == w && height > 0);
        if (moving) host.postInvalidateOnAnimation();
        next.set(left + motion.side, glassTop, left + w - motion.side, glassTop + glassHeight);
        boolean resized = width != w || height != total || rowHeight != h || dark != night;
        float nextRadius = Math.min(motion.radius, Math.min(next.width(), next.height()) * .5f);
        int nextAccent = TabTint.focusTint(GlassConfig.tabColor, night);
        boolean changed = resized || !body.equals(next) || radius != nextRadius || accent != nextAccent;
        if (width != w || dark != night || accent != nextAccent) {
            int ink = TabTint.blend(nextAccent, night ? 0xffffffff : 0xff273549, .25f);
            int clear = ink & 0xffffff;
            divider = new LinearGradient(0, 0, Math.max(1, w), 0, new int[]{clear, ink, ink, clear},
                    new float[]{.08f, .19f, .81f, .92f}, Shader.TileMode.CLAMP);
        }
        accent = nextAccent;
        radius = nextRadius;
        body.set(next);
        if (editor != null) {
            reply.update(accent);
            float column = QQChatLayout.columnInset(motion.side, h, dp, radius);
            boolean hasEffect = views.effect != null && views.effect.isShown();
            send.update(night, dt, hasEffect, column);
            float targetColumn = QQChatLayout.columnInset(targetSide, h, dp, targetRadius);
            spacing.update(column, targetColumn, moving, views.send.getBackground() == send, reply.active() && !hasEffect);
            positionInlineTools();
        }
        if (resized) {
            width = w;
            height = total;
            rowHeight = h;
            dark = night;
            sheen = new LinearGradient(0, 0, 0, Math.max(1, height),
                    night ? 0x303b4354 : 0x57ffffff, night ? 0x50131a26 : 0x2cd0daea,
                    Shader.TileMode.CLAMP);
        }
        float focused = focusedEditor ? 1 : 0;
        if (animate) focus.animateTo(focused);
        else focus.snapTo(focused);
        changed |= focus.isRunning();
        if (focus.update(dt)) host.postInvalidateOnAnimation();
        changed |= animateTool(dt);
        if (Build.VERSION.SDK_INT >= 31 && host.isHardwareAccelerated() && !failed) {
            View child = messages.getChildAt(0);
            if (child != null) child.getLocationInWindow(pos);
            int y = child == null ? 0 : pos[1];
            if (resized || raw == null || !raw.hasDisplayList() || lastX != anchor[0]
                    || lastY != anchor[1] || first != child || scroll != y || messages.isDirty() || views.messageScrollChanged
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

    private int screenCorner() {
        if (Build.VERSION.SDK_INT < 31) return 0;
        WindowInsets insets = host.getRootWindowInsets();
        if (insets == null || insets.isVisible(WindowInsets.Type.ime())) return 0;
        RoundedCorner left = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT);
        RoundedCorner right = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT);
        return Math.max(left == null ? 0 : left.getRadius(), right == null ? 0 : right.getRadius());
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

    // QQ owns all vertical spacing, including transitions to the IME.
    private void spaceTools() {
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
        if (desired == inset) return;
        inset = desired;
        tools.setPaddingRelative(startPadding + inset, tools.getPaddingTop(),
                endPadding + inset, tools.getPaddingBottom());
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
            int scrollX = source == wallpaper ? 0 : source.getScrollX();
            c.translate(QQChatLayout.messageX(pos[0], anchor[0], scrollX), y);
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
            // One continuous glass surface. The seam fades before the curved
            // ends and disappears entirely when QQ detaches the shortcuts.
            if (joined) {
                paint.setShader(divider);
                paint.setAlpha(Math.round((dark ? 30 : 22) + 18 * focus.value()));
                paint.setStrokeWidth(Math.max(1, .5f * dp));
                c.drawLine(0, rowHeight, width, rowHeight, paint);
                paint.setShader(null);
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
                HostDiagnostics.record(row, editor == null ? DiagnosticEvent.QQ_MUTED_DRAW
                        : DiagnosticEvent.QQ_CHAT_DRAW, views.page);
            }
            if (joined && !toolsReported) {
                toolsReported = true;
                HostDiagnostics.record(tools, DiagnosticEvent.QQ_TOOLS_DRAW, views.page);
            }
        } finally {
            c.restoreToCount(save);
        }
    }

    void restore() {
        releaseTool();
        effect.restore();
        expand.restore();
        if (editor != null) {
            send.restore();
            reply.restore();
            spacing.restore();
        }
        if (tools != null && inset > 0 && tools.getPaddingStart() == startPadding + inset
                && tools.getPaddingEnd() == endPadding + inset) {
            tools.setPaddingRelative(startPadding, tools.getPaddingTop(), endPadding, tools.getPaddingBottom());
        }
        if (Build.VERSION.SDK_INT >= 31 && raw != null) raw.discardDisplayList();
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
