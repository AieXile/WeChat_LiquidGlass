package io.github.liuran001.mmliquidglass;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import java.lang.reflect.Method;
import java.util.WeakHashMap;

// Keep QQ's keyboard, scroll anchors and hit testing on the original list.
// Ask its layout manager to retain real adjacent rows for the glass strips.
final class QQChatViewport extends Drawable {
    private static final String RV = "androidx.recyclerview.widget.";
    private static final WeakHashMap<Object, int[]> spaces = new WeakHashMap<>();
    private static Method hooked;
    private final ViewGroup list, host;
    private final Object manager;
    private final int[] space = new int[2], origin = new int[2], pos = new int[2];
    private View first, last;
    private int firstY, lastY, noticeTop, noticeBottom, composerTop;
    private boolean reported, failed, noticeDrawn, bridging;
    private final String page;

    static QQChatViewport bind(ViewGroup list, String page) {
        View host = list;
        for (String type : new String[]{"com.tencent.aio.widget.bounce.AIORefreshLayout",
                "com.tencent.mobileqq.aio.widget.EdgeTransparentView",
                "com.tencent.mobileqq.aio.widget.AIOMsgListGroup"}) {
            if (!(host.getParent() instanceof ViewGroup)) return null;
            host = (View) host.getParent();
            if (!type.equals(host.getClass().getName())) return null;
        }
        try {
            Object manager = list.getClass().getMethod("getLayoutManager").invoke(list);
            if (manager == null || !(RV + "AIOLayoutManager").equals(manager.getClass().getName())) return null;
            Class<?> type = manager.getClass().getSuperclass();
            if (type == null || !(RV + "AIOLinearLayoutManager").equals(type.getName())) return null;
            Class<?> state = type.getClassLoader().loadClass(RV + "RecyclerView$State");
            Method calculate = type.getDeclaredMethod("calculateExtraLayoutSpace", state, int[].class);
            if (calculate.getReturnType() != void.class) return null;
            if (!calculate.equals(hooked)) {
                LiquidGlassModule.hookAfter(calculate, chain -> {
                    int[] extra = spaces.get(chain.getThisObject());
                    if (extra != null) ChatViewportGeometry.reserveEdges((int[]) chain.getArg(1), extra[0], extra[1]);
                });
                hooked = calculate;
                LiquidGlassModule.log(4, "QQ AIO extra layout hook installed");
            }
            return new QQChatViewport(list, (ViewGroup) host, manager, page);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LiquidGlassModule.logErr("QQ message extension unavailable", e);
            return null;
        }
    }

    private QQChatViewport(ViewGroup list, ViewGroup host, Object manager, String page) {
        this.page = page;
        this.list = list;
        this.host = host;
        this.manager = manager;
        spaces.put(manager, space);
        host.getOverlay().add(this);
    }

    boolean update(QQChatLayout<View> views, int gap) {
        if (failed) return false;
        host.getLocationInWindow(origin);
        list.getLocationInWindow(pos);
        int top = pos[1], bottom = top + list.getHeight();
        int above = 0;
        if (views.title != null && views.title.isShown()) {
            views.title.getLocationInWindow(pos);
            above = Math.max(0, top - pos[1] + views.title.getTop());
        }
        int below = views.row == null ? 0 : below(views, bottom);
        // During a panel transition never expand the recycling window to the
        // full height of the keyboard or to a different page's bounds.
        above = Math.min(above, views.title == null ? 0 : views.title.getHeight() + views.title.getTop() + gap);

        if (space[0] != above || space[1] != below) {
            space[0] = above;
            space[1] = below;
            list.requestLayout();
            LiquidGlassModule.log(4, "QQ AIO extra px=" + above + "/" + below);
        }
        int y = bottom - origin[1];
        int start = top - origin[1];
        if (composerTop != y || noticeTop != start - gap || noticeBottom != start
                || getBounds().bottom != y + below || getBounds().right != host.getWidth()) {
            noticeTop = start - gap;
            noticeBottom = start;
            composerTop = y;
            setBounds(0, gap > 0 ? noticeTop : y, host.getWidth(), y + below);
            invalidateSelf();
        }
        if (gap > 0) {
            View head = list.getChildAt(0);
            if (head != null) head.getLocationInWindow(pos);
            if (first != head || firstY != pos[1]) invalidateSelf();
            first = head;
            firstY = pos[1];
        } else first = null;
        View child = list.getChildAt(list.getChildCount() - 1);
        if (child != null) child.getLocationInWindow(pos);
        if (last != child || lastY != pos[1] || list.isDirty() || views.messageScrollChanged) invalidateSelf();
        last = child;
        lastY = pos[1];
        if (bridging != (gap > 0)) {
            bridging = gap > 0;
            noticeDrawn = false;
        }
        return true;
    }

    private int below(QQChatLayout<View> views, int bottom) {
        View end = views.tools != null && views.tools.isShown() ? views.tools : views.row;
        end.getLocationInWindow(pos);
        int edge = Math.min(origin[1] + host.getHeight(), pos[1] + end.getHeight());
        // Include a group shortcut row without reserving space for the IME.
        int inputHeight = views.row.getHeight() + 2;
        if (views.row.getParent() instanceof View && views.row.getParent().getParent() instanceof View) {
            View container = (View) views.row.getParent().getParent();
            if (QQChatLayout.INPUT_WRAP.equals(container.getClass().getName())) {
                inputHeight = Math.max(inputHeight, container.getHeight());
            }
        }
        return Math.min(Math.max(0, edge - bottom), inputHeight + (end == views.row ? 0 : end.getHeight()));
    }

    // Paint the two clipped strips behind QQ's controls, never the list itself.
    @Override public void draw(Canvas c) {
        if (failed || getBounds().isEmpty() || !list.isShown()) return;
        int save = c.save();
        try {
            host.getLocationInWindow(origin);
            if (noticeTop < noticeBottom) drawStrip(c, noticeTop, noticeBottom, false);
            drawStrip(c, composerTop, getBounds().bottom, true);
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LiquidGlassModule.logErr("QQ message extension disabled", e);
        } finally {
            c.restoreToCount(save);
        }
    }

    private void drawStrip(Canvas c, int top, int bottom, boolean composer) {
        int save = c.save();
        try {
            if (!c.clipRect(0, top, host.getWidth(), bottom)) return;
            for (int i = 0; i < list.getChildCount(); i++) {
                View child = list.getChildAt(i);
                if (child.getVisibility() != View.VISIBLE || child.getAlpha() <= 0) continue;
                child.getLocationInWindow(pos);
                int y = pos[1] - origin[1];
                if (y >= bottom || y + child.getHeight() <= top) continue;
                int layer = c.save();
                c.translate(QQChatLayout.messageX(pos[0], origin[0], child.getScrollX()), y);
                child.draw(c);
                c.restoreToCount(layer);
                if (!composer && !noticeDrawn) {
                    noticeDrawn = true;
                    HostDiagnostics.record(list, DiagnosticEvent.QQ_NOTICE_DRAW, page);
                }
                if (composer && !reported) {
                    reported = true;
                    LiquidGlassModule.log(4, "QQ message reached composer");
                }
            }
        } finally {
            c.restoreToCount(save);
        }
    }

    void restore() {
        host.getOverlay().remove(this);
        if (spaces.remove(manager, space)) list.requestLayout();
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
