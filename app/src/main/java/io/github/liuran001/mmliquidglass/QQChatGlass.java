package io.github.liuran001.mmliquidglass;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RecordingCanvas;
import android.graphics.RectF;
import android.graphics.RenderNode;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

// Paint below the existing QQ controls. No overlay, extra touch target or reparenting.
final class QQChatGlass extends Drawable {
    private final View bar;
    private final QQChatLayout<View> views;
    private final ViewGroup messages;
    private final float dp;
    private final float originalX, appliedX;
    private final int pad;
    private final int[] origin = new int[2], pos = new int[2];
    private final RectF rect = new RectF();
    private final Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final KyantGlassRenderer renderer;
    private final QQGlassMotion primary, secondary;
    private final ScrollEdge edge;
    private RenderNode raw;
    private boolean dark, failed, focused;
    private final QQChatHeader header;
    private int lastY, lastX, width, height, scroll;
    private View first;
    private boolean reported;

    QQChatGlass(View bar, QQChatLayout<View> views, QQChatShadows shadows) {
        this.bar = bar;
        this.views = views;
        messages = (ViewGroup) views.messages;
        dp = bar.getResources().getDisplayMetrics().density;
        pad = Math.round(28 * dp);
        renderer = new KyantGlassRenderer(dp, false);
        header = bar == views.title ? new QQChatHeader((ViewGroup) bar, dp) : null;
        primary = new QQGlassMotion((ViewGroup) bar, dp, header == null);
        secondary = header == null ? null : new QQGlassMotion((ViewGroup) bar, dp, false);
        if (Build.VERSION.SDK_INT >= 31 && shadows != null) {
            shadows.add(bar, primary, header != null);
            if (secondary != null) shadows.add(bar, secondary, true);
        }
        edge = header != null && Build.VERSION.SDK_INT >= 31 && bar.getParent() instanceof View
                ? new ScrollEdge(bar, views.wallpaper, messages, dp, (View) bar.getParent()) : null;
        // Shift the entire input row by 1dp. The editor, send button and
        // touch bounds stay aligned, and the shortcut row stays centered.
        originalX = bar.getTranslationX();
        appliedX = bar == views.row ? originalX + Math.round(dp) : originalX;
        if (appliedX != originalX) bar.setTranslationX(appliedX);
    }

    void touch(MotionEvent event) {
        primary.touch(event);
        if (secondary != null) secondary.touch(event);
    }

    void update(boolean night) {
        if (!bar.isShown() || bar.getWidth() == 0 || bar.getHeight() == 0) return;
        bar.getLocationInWindow(origin);
        View child = messages.getChildAt(0);
        if (child != null) child.getLocationInWindow(pos);
        int y = child == null ? 0 : pos[1];
        boolean focus = bar == views.row && views.editor.hasFocus();
        boolean changed = dark != night || width != bar.getWidth() || height != bar.getHeight();
        boolean moved = lastX != origin[0] || lastY != origin[1] || first != child || scroll != y
                || (messages.isShown() && messages.isDirty())
                || (views.wallpaper != null && views.wallpaper.isShown() && views.wallpaper.isDirty());
        boolean effects = focus != focused;
        if (header != null) {
            effects |= header.update(views.back, views.menu, primary.moving() || secondary.moving());
            effects |= primary.update(header.back);
            effects |= secondary.update(header.actions);
            if (Build.VERSION.SDK_INT >= 31 && edge != null) effects |= edge.changed();
        } else {
            boolean input = bar == views.row;
            float bottom = bar.getHeight() - (input ? 0 : bar.getPaddingBottom());
            float top = input ? 0 : bar.getPaddingTop();
            float side = (input ? QQChatLayout.INPUT_SIDE_DP : 16) * dp;
            float gap = (input ? QQChatLayout.INPUT_GAP_DP : 2) * dp;
            rect.set(side, top + gap, bar.getWidth() - side, bottom - gap);
            effects |= primary.update(rect);
        }
        focused = focus;
        dark = night;
        first = child;
        scroll = y;
        lastX = origin[0];
        lastY = origin[1];
        width = bar.getWidth();
        height = bar.getHeight();
        if (edge == null && Build.VERSION.SDK_INT >= 31 && !failed && bar.isHardwareAccelerated()
                && (changed || moved || raw == null || !raw.hasDisplayList())) {
            try {
                record();
                changed = true;
            } catch (RuntimeException | LinkageError e) {
                raw = null;
                failed = true;
                LiquidGlassModule.logErr("QQ glass using translucent fallback", e);
            }
        }
        if (changed || effects) invalidateSelf();
    }

    @androidx.annotation.RequiresApi(31)
    private void record() {
        if (raw == null) raw = new RenderNode("QQ chat strip");
        int w = width + 2 * pad, h = height + 2 * pad;
        raw.setPosition(0, 0, w, h);
        RecordingCanvas c = raw.beginRecording(w, h);
        try {
            c.drawColor(dark ? 0xff151920 : 0xffedf2f9);
            c.translate(pad, pad);
            if (views.wallpaper != null && views.wallpaper.isShown()) sample(c, views.wallpaper);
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
        int y = pos[1] - origin[1];
        if (y >= height + pad || y + source.getHeight() <= -pad) return;
        int save = c.save();
        try {
            c.translate(pos[0] - origin[0], y);
            source.draw(c);
        } finally {
            c.restoreToCount(save);
        }
    }

    @Override public void draw(Canvas c) {
        if (width == 0 || height == 0) return;
        if (header != null) {
            RenderNode source = raw;
            int inset = pad;
            if (Build.VERSION.SDK_INT >= 31 && edge != null && c.isHardwareAccelerated()) {
                source = edge.draw(c, dark);
                inset = edge.pad;
            }
            drawGroup(c, primary, 0, source, inset);
            drawGroup(c, secondary, 1, source, inset);
            if (!header.back.isEmpty() && !header.actions.isEmpty()) report(DiagnosticEvent.QQ_TITLE_DRAW);
        } else {
            boolean input = bar == views.row;
            rect.set(primary.glass);
            if (rect.isEmpty()) return;
            float radius = QQChatLayout.radius(rect.height(), dp);
            renderer.draw(c, 0, KyantGlassRenderer.BAR, raw, pad, rect, radius, dark, 0,
                    primary.light, primary.glow());
            report(input ? DiagnosticEvent.QQ_CHAT_DRAW : DiagnosticEvent.QQ_TOOLS_DRAW);
            if (focused) {
                tint.setStyle(Paint.Style.STROKE);
                tint.setStrokeWidth(dp);
                tint.setColor(dark ? 0x665abaff : 0x420099ff);
                c.drawRoundRect(rect, radius, radius, tint);
            }
        }
    }

    private void report(DiagnosticEvent event) {
        if (reported) return;
        reported = true;
        bar.post(() -> HostDiagnostics.record(bar, event));
    }

    private void drawGroup(Canvas c, QQGlassMotion motion, int slot, RenderNode source, int inset) {
        RectF bounds = motion.glass;
        if (bounds.isEmpty()) return;
        renderer.draw(c, slot, KyantGlassRenderer.HEADER_BUTTON, source, inset, bounds,
                bounds.height() * .5f, dark, 0, motion.light, motion.glow());
    }

    void restore() {
        if (appliedX != originalX && bar.getTranslationX() == appliedX) bar.setTranslationX(originalX);
        primary.reset();
        if (secondary != null) secondary.reset();
        if (Build.VERSION.SDK_INT >= 31 && edge != null) edge.detach();
        if (header != null) header.restore();
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
