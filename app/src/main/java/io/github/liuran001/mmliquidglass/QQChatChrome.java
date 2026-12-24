package io.github.liuran001.mmliquidglass;

import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import java.util.ArrayList;

// QQ places the blur behind the toolbar and composer in separate branches.
// Match in window coordinates so that keyboard motion and navigation insets
// don't require fixed dimensions or a version-specific resource id.
final class QQChatChrome {
    private final ArrayList<Layer> hidden = new ArrayList<>(3);
    private final int[] pos = new int[2];
    private int originalTitleHeight;

    // The native blur keeps its original height when the glass header grows.
    // It may first become visible after the new title has been measured.
    void rememberTitle(View title) {
        ViewGroup.LayoutParams params = title.getLayoutParams();
        originalTitleHeight = params != null && params.height > 0 ? params.height : title.getHeight();
    }

    void update(QQChatLayout<View> views) {
        // The two blur wrappers move independently of the controls during
        // exit and keyboard transitions. Once identified, follow that exact
        // instance until the corresponding surface is unbound.
        for (Layer layer : hidden) {
            layer.used = false;
            if (layer.owner != null && (layer.owner == views.title || layer.owner == views.row)
                    && layer.view.isAttachedToWindow() && layer.parent == layer.view.getParent()) {
                layer.hide();
            }
        }
        View row = views.row;
        int tolerance = Math.max(2, Math.round(2 * row.getResources().getDisplayMetrics().density));
        if (views.title != null && views.title.getParent() instanceof View) {
            View parent = (View) views.title.getParent();
            match(views, parent, parent, true, tolerance);
        }
        View container = row;
        for (View v = row; v.getParent() instanceof View; ) {
            v = (View) v.getParent();
            if ("com.tencent.mobileqq.aio.input.view.InterceptableRelativeLayout".equals(v.getClass().getName())) {
                container = v;
                break;
            }
            if (v.getHeight() > row.getHeight() * 3) break;
        }
        View end = views.tools != null && views.tools.isShown() && views.tools.getHeight() > 0
                ? views.tools : container;
        match(views, container, end, false, tolerance);
        if (container != row && row.getParent() instanceof ViewGroup) {
            ViewGroup parent = (ViewGroup) row.getParent();
            View line = parent.getChildAt(0);
            if (line instanceof ImageView && !line.isClickable() && line.getTop() == 0
                    && line.getHeight() <= tolerance && line.getWidth() == row.getWidth()) hide(line, null);
        }
        for (int i = hidden.size() - 1; i >= 0; i--) {
            if (!hidden.get(i).used) hidden.remove(i).restore();
        }
    }

    private void match(QQChatLayout<View> views, View start, View end, boolean title, int tolerance) {
        View owner = title ? views.title : views.row;
        for (Layer layer : hidden) if (layer.used && layer.owner == owner) return;
        start.getLocationInWindow(pos);
        int x = pos[0], top = pos[1];
        end.getLocationInWindow(pos);
        int bottom = pos[1] + end.getHeight();
        int nativeHeight = title && originalTitleHeight > 0 ? views.title.getTop() + originalTitleHeight : 0;
        View match = null;
        for (View blur : views.blurLayers) {
            if (title && blur.getParent() != start.getParent()) continue;
            if (Math.abs(blur.getWidth() - start.getWidth()) > tolerance) continue;
            blur.getLocationInWindow(pos);
            if (Math.abs(x - pos[0]) > tolerance || Math.abs(top - pos[1]) > tolerance
                    || !QQChatLayout.matchesHeight(blur.getHeight(), bottom - top, nativeHeight, tolerance)) continue;
            if (match != null) return;
            match = blur;
        }
        if (match != null) hide(match, owner);
    }

    private void hide(View view, View owner) {
        for (Layer layer : hidden) {
            if (layer.view == view) {
                layer.hide();
                return;
            }
        }
        Layer layer = new Layer(view, owner);
        hidden.add(layer);
        layer.hide();
    }

    void restore() {
        originalTitleHeight = 0;
        for (Layer layer : hidden) layer.restore();
        hidden.clear();
    }

    private static final class Layer {
        final View view, owner;
        final android.view.ViewParent parent;
        final Rect empty = new Rect(), current = new Rect();
        Rect originalClip;
        float alpha;
        boolean used;
        Layer(View view, View owner) {
            this.view = view;
            this.owner = owner;
            parent = view.getParent();
            originalClip = view.getClipBounds();
        }
        void hide() {
            used = true;
            // A native transition can animate alpha after pre-draw.
            if (owner != null && (!view.getClipBounds(current) || !current.isEmpty())) {
                originalClip = view.getClipBounds();
                view.setClipBounds(empty);
            }
            if (view.getAlpha() == 0) return;
            alpha = view.getAlpha();
            view.setAlpha(0);
        }
        void restore() {
            if (owner != null && view.getClipBounds(current) && current.equals(empty)) {
                view.setClipBounds(originalClip);
            }
            if (view.getAlpha() == 0) view.setAlpha(alpha);
        }
    }
}
