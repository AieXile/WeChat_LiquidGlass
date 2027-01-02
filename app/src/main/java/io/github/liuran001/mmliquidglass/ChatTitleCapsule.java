package io.github.liuran001.mmliquidglass;

import android.graphics.Canvas;
import android.graphics.RectF;
import android.graphics.RenderNode;
import android.text.Layout;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

// Draw behind the host's own title. Never copy text, replace its background
// or take over clicks. Coordinates are local to the header's background.
final class ChatTitleCapsule {
    final RectF bounds = new RectF();
    private final RectF content = new RectF();
    private final RectF rowContent = new RectF();
    private final ChatHeaderGeometry.Capsule shape = new ChatHeaderGeometry.Capsule();

    void begin() { content.setEmpty(); }

    void include(View child) { includeAt(child, child.getX(), child.getY()); }

    float contentShiftY() { return bounds.isEmpty() ? 0 : shape.contentShiftY; }

    void includeAt(View child, float x, float y) {
        measure(content, child, x, y);
    }

    // QQ's status dot and chevron can be compound drawables outside the text
    // layout. Use the full row horizontally, keeping the measured baselines.
    void includeStatusAt(View row, float y) {
        rowContent.setEmpty();
        measure(rowContent, row, 0, 0);
        float sx = row.getScaleX(), sy = row.getScaleY();
        float left = row.getX() + (1 - sx) * row.getPivotX();
        float top = y + (1 - sy) * row.getPivotY();
        float start = rowContent.isEmpty() ? 0 : rowContent.top;
        float end = rowContent.isEmpty() ? row.getHeight() : rowContent.bottom;
        content.union(left, top + sy * start, left + sx * row.getWidth(), top + sy * end);
    }

    private static void measure(RectF content, View child, float x, float y) {
        if (child.getVisibility() != View.VISIBLE || child.getAlpha() <= 0
                || child.getWidth() <= 0 || child.getHeight() <= 0) return;
        if (child instanceof TextView text) {
            Layout layout = text.getLayout();
            if (layout == null || text.length() == 0 || layout.getLineCount() == 0) return;
            // The layout can span the entire available title width for a short name.
            float origin = x + text.getCompoundPaddingLeft() - text.getScrollX();
            float baseline = y + text.getBaseline() - text.getScrollY();
            float top = baseline + layout.getLineAscent(0);
            float bottom = baseline + layout.getLineDescent(0);
            content.union(Math.max(x, origin + layout.getLineLeft(0)), Math.max(y, top),
                    Math.min(x + text.getWidth(), origin + layout.getLineRight(0)), Math.min(y + text.getHeight(), bottom));
        } else if (child instanceof ImageView) {
            content.union(x, y, x + child.getWidth(), y + child.getHeight());
        } else if (child instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View item = group.getChildAt(i);
                measure(content, item, x - group.getScrollX() + item.getX(), y - group.getScrollY() + item.getY());
            }
        }
    }

    boolean finish(RectF back, RectF actions, int height, float dp) {
        if (back.isEmpty() || actions.isEmpty() || !shape.fit(content.left, content.right,
                content.top, content.bottom, Math.min(back.right, actions.right),
                Math.max(back.left, actions.left), height, dp, back.top, back.bottom)) {
            if (bounds.isEmpty()) return false;
            bounds.setEmpty();
            return true;
        }
        if (bounds.left == shape.left && bounds.top == shape.top
                && bounds.right == shape.right && bounds.bottom == shape.bottom) return false;
        bounds.set(shape.left, shape.top, shape.right, shape.bottom);
        return true;
    }

    void draw(KyantGlassRenderer renderer, Canvas canvas, RenderNode source, int pad, boolean dark) {
        if (!bounds.isEmpty()) renderer.drawTitle(canvas, source, pad, bounds, dark);
    }
}
