package io.github.liuran001.mmliquidglass;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RecordingCanvas;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;

// Draw all four shadows together in the chat controls' common parent. No
// per-row clipping, and neither lower shadow can darken its neighbour's lens.
@androidx.annotation.RequiresApi(31)
final class QQChatShadows extends Drawable {
    private final ViewGroup host;
    private final float dp;
    private final int pad;
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArrayList<Shape> shapes = new ArrayList<>(4);
    private final Path interiors = new Path();
    private final int[] origin = new int[2], pos = new int[2];
    private final RenderEffect blur;

    static QQChatShadows bind(QQChatLayout<View> views) {
        if (!views.row.isHardwareAccelerated()) return null;
        for (View v = views.row; v.getParent() instanceof ViewGroup;) {
            v = (View) v.getParent();
            if (QQChatLayout.ROOT.equals(v.getClass().getName())) break;
            if (v.getHeight() > views.row.getHeight() && contains(v, views.title)
                    && contains(v, views.tools) && !contains(v, views.messages)) {
                return new QQChatShadows((ViewGroup) v);
            }
        }
        return null;
    }

    private static boolean contains(View parent, View child) {
        if (child == null) return true;
        for (View v = child; v.getParent() instanceof View; v = (View) v.getParent()) {
            if (v.getParent() == parent) return true;
        }
        return false;
    }

    private QQChatShadows(ViewGroup host) {
        this.host = host;
        dp = host.getResources().getDisplayMetrics().density;
        pad = (int) Math.ceil(16 * dp);
        ink.setColor(0x20000000);
        blur = RenderEffect.createBlurEffect(5f * dp, 5f * dp, Shader.TileMode.DECAL);
        host.getOverlay().add(this);
    }

    void add(View bar, QQGlassMotion motion, boolean header) {
        shapes.add(new Shape(bar, motion.glass, header));
    }

    void update() {
        host.getLocationInWindow(origin);
        boolean changed = getBounds().width() != host.getWidth() || getBounds().height() != host.getHeight();
        if (changed) setBounds(0, 0, host.getWidth(), host.getHeight());
        for (Shape shape : shapes) changed |= shape.update();
        if (changed) {
            interiors.rewind();
            for (Shape shape : shapes) {
                if (!shape.bounds.isEmpty()) interiors.addRoundRect(shape.bounds, shape.radius,
                        shape.radius, Path.Direction.CW);
            }
            invalidateSelf();
        }
    }

    @Override public void draw(Canvas canvas) {
        if (!canvas.isHardwareAccelerated() || interiors.isEmpty()) return;
        int save = canvas.save();
        try {
            canvas.clipOutPath(interiors);
            for (Shape shape : shapes) if (!shape.bounds.isEmpty()) shape.draw(canvas);
        } finally {
            canvas.restoreToCount(save);
        }
    }

    void detach() {
        host.getOverlay().remove(this);
        for (Shape shape : shapes) shape.node.discardDisplayList();
        shapes.clear();
    }

    private final class Shape {
        final View bar;
        final RectF glass, bounds = new RectF(), next = new RectF();
        final boolean header;
        final RenderNode node = new RenderNode("QQ glass shadow");
        float radius, width, height;

        Shape(View bar, RectF glass, boolean header) {
            this.bar = bar;
            this.glass = glass;
            this.header = header;
            node.setRenderEffect(blur);
        }

        boolean update() {
            next.setEmpty();
            if (!glass.isEmpty() && bar.isShown() && bar.getAlpha() > 0) {
                bar.getLocationInWindow(pos);
                next.set(glass);
                next.offset(pos[0] - origin[0], pos[1] - origin[1]);
            }
            if (next.equals(bounds)) return false;
            bounds.set(next);
            radius = header ? glass.height() * .5f : QQChatLayout.radius(glass.height(), dp);
            return true;
        }

        void draw(Canvas c) {
            if (width != bounds.width() || height != bounds.height() || !node.hasDisplayList()) {
                width = bounds.width();
                height = bounds.height();
                node.setPosition(0, 0, (int) Math.ceil(width) + 2 * pad, (int) Math.ceil(height) + 2 * pad);
                RecordingCanvas rc = node.beginRecording();
                try {
                    rc.drawRoundRect(pad, pad, pad + width, pad + height, radius, radius, ink);
                } finally {
                    node.endRecording();
                }
            }
            int save = c.save();
            c.translate(bounds.left - pad, bounds.top - pad + dp);
            c.drawRenderNode(node);
            c.restoreToCount(save);
        }
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
