package io.github.liuran001.mmliquidglass;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.RenderNode;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

// Only the header has two independently moving lenses.
final class QQChatGlass extends Drawable {
    private final ViewGroup bar;
    private final QQChatLayout<View> views;
    private final KyantGlassRenderer renderer;
    private final QQGlassMotion primary, secondary;
    private final ScrollEdge edge;
    private final QQChatHeader header;
    private boolean dark, reported, sampledSwipe;

    QQChatGlass(QQChatLayout<View> views, QQChatShadows shadows) {
        bar = (ViewGroup) views.title;
        this.views = views;
        float dp = bar.getResources().getDisplayMetrics().density;
        renderer = new KyantGlassRenderer(dp, false);
        header = new QQChatHeader(bar, dp);
        primary = new QQGlassMotion(bar, dp);
        secondary = new QQGlassMotion(bar, dp);
        if (Build.VERSION.SDK_INT >= 31 && shadows != null) {
            shadows.add(bar, primary.glass, true);
            shadows.add(bar, secondary.glass, true);
            shadows.add(bar, header.capsule.bounds, true);
        }
        edge = Build.VERSION.SDK_INT >= 31 && bar.getParent() instanceof View
                ? new ScrollEdge(bar, views.wallpaper, (ViewGroup) views.messages, dp, (View) bar.getParent()) : null;
    }

    void touch(MotionEvent event) {
        primary.touch(event);
        secondary.touch(event);
    }

    void update(boolean night) {
        if (!bar.isShown() || bar.getWidth() == 0 || bar.getHeight() == 0) return;
        boolean changed = header.update(views.back, views.menu, primary.moving() || secondary.moving());
        changed |= primary.update(header.back);
        changed |= secondary.update(header.actions);
        if (Build.VERSION.SDK_INT >= 31 && edge != null) changed |= edge.changed(views.messageScrollChanged);
        if (changed || dark != night) invalidateSelf();
        dark = night;
    }

    @Override public void draw(Canvas c) {
        RenderNode source = null;
        int inset = 0;
        if (Build.VERSION.SDK_INT >= 31 && edge != null && c.isHardwareAccelerated()) {
            source = edge.draw(c, dark);
            inset = edge.pad;
            if (source != null && sampledSwipe != edge.sampledHorizontalScroll) {
                sampledSwipe = edge.sampledHorizontalScroll;
                HostDiagnostics.record(bar, DiagnosticEvent.QQ_TITLE_SWIPE,
                        views.page + (sampledSwipe ? "已按消息横移取样" : "当前取样区无横移"));
            }
        }
        header.capsule.draw(renderer, c, source, inset, dark);
        drawGroup(c, primary, 0, source, inset);
        drawGroup(c, secondary, 1, source, inset);
        if (!reported && !header.back.isEmpty() && !header.actions.isEmpty()) {
            reported = true;
            HostDiagnostics.record(bar, DiagnosticEvent.QQ_TITLE_DRAW, views.page);
        }
    }

    private void drawGroup(Canvas c, QQGlassMotion motion, int slot, RenderNode source, int inset) {
        RectF bounds = motion.glass;
        if (bounds.isEmpty()) return;
        renderer.draw(c, slot, KyantGlassRenderer.HEADER_BUTTON, source, inset, bounds,
                bounds.height() * .5f, dark, 0, motion.light, motion.glow());
    }

    void restore() {
        primary.reset();
        secondary.reset();
        if (Build.VERSION.SDK_INT >= 31 && edge != null) edge.detach();
        header.restore();
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
