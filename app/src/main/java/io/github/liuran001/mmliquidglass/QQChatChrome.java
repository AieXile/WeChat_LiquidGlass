package io.github.liuran001.mmliquidglass;

import android.graphics.Rect;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import java.util.ArrayList;

// QQ places the blur behind the toolbar and composer in separate branches.
// Match in window coordinates so that keyboard motion and navigation insets
// don't require fixed dimensions or a version-specific resource id.
final class QQChatChrome {
    private final ArrayList<Layer> hidden = new ArrayList<>(3);
    private final ArrayList<Fill> fills = new ArrayList<>();
    private final ArrayList<PanelIcon> panelIcons = new ArrayList<>();
    private final int[] pos = new int[2];
    private int originalTitleHeight;

    // The native blur keeps its original height when the glass header grows.
    // It may first become visible after the new title has been measured.
    void rememberTitle(View title) {
        ViewGroup.LayoutParams params = title.getLayoutParams();
        originalTitleHeight = params != null && params.height > 0 ? params.height : title.getHeight();
    }

    void update(QQChatLayout<View> views, boolean dark) {
        for (Fill fill : fills) fill.used = false;
        for (PanelIcon icon : panelIcons) icon.used = false;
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
        float dp = row.getResources().getDisplayMetrics().density;
        int tolerance = Math.max(2, Math.round(2 * dp));
        if (views.title != null && views.title.getParent() instanceof ViewGroup) {
            ViewGroup parent = (ViewGroup) views.title.getParent();
            match(views, parent, parent, true, tolerance);
            fill(parent, false, dark, dp);
            for (int i = 0; i < parent.getChildCount(); i++) {
                View line = parent.getChildAt(i);
                if (line instanceof ImageView && !line.isClickable() && line.getWidth() == parent.getWidth()
                        && line.getHeight() <= tolerance && line.getTop() == views.title.getBottom()) hide(line, null);
            }
        }
        View container = row;
        for (View v = row; v.getParent() instanceof View; ) {
            v = (View) v.getParent();
            if (QQChatLayout.INPUT_WRAP.equals(v.getClass().getName())) {
                container = v;
                break;
            }
            if (v.getHeight() > row.getHeight() * 3) break;
        }
        View end = views.tools != null && views.tools.isShown() && views.tools.getHeight() > 0
                ? views.tools : container;
        match(views, container, end, false, tolerance);
        if (!dark) {
            for (View icon : views.panelIcons) {
                if (icon instanceof ImageView && icon.isShown()) shadeIcon(icon);
            }
        }
        if (container != row && row.getParent() instanceof ViewGroup) {
            ViewGroup parent = (ViewGroup) row.getParent();
            View line = parent.getChildAt(0);
            if (line instanceof ImageView && !line.isClickable() && line.getTop() == 0
                    && line.getHeight() <= tolerance && line.getWidth() == row.getWidth()) hide(line, null);
            sections(parent, dark, dp);
        }
        for (int i = hidden.size() - 1; i >= 0; i--) {
            if (!hidden.get(i).used) hidden.remove(i).restore();
        }
        for (int i = fills.size() - 1; i >= 0; i--) {
            if (!fills.get(i).used) fills.remove(i).restore();
        }
        for (int i = panelIcons.size() - 1; i >= 0; i--) {
            if (!panelIcons.get(i).used) panelIcons.remove(i).restore();
        }
    }

    // QQ can insert a horizontally scrolling strip above the editor. Only
    // touch its chip containers. Keep native badges and icon colors intact.
    private void sections(ViewGroup parent, boolean dark, float dp) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View wrapper = parent.getChildAt(i);
            if (!(wrapper instanceof android.widget.LinearLayout) || !wrapper.isShown()) continue;
            View child = ((ViewGroup) wrapper).getChildAt(0);
            if (child instanceof android.widget.FrameLayout) {
                groupShortcuts((ViewGroup) child, dark, dp);
            }
            if (!(child instanceof ViewGroup) || !QQChatLayout.SECTIONS.equals(child.getClass().getName())) continue;
            ViewGroup strip = (ViewGroup) child;
            fill(wrapper, false, dark, dp);
            fill(strip, false, dark, dp);
            for (int j = 0; j < strip.getChildCount(); j++) {
                View tile = strip.getChildAt(j);
                if (!(tile instanceof android.widget.RelativeLayout)) continue;
                View chip = ((ViewGroup) tile).getChildAt(0);
                if (!(chip instanceof android.widget.LinearLayout)) continue;
                fill(tile, false, dark, dp);
                fill(chip, true, dark, dp);
            }
        }
    }

    // The group strip is a separate RecyclerView. Its trailing fade is a
    // sibling of the list, immediately before the clickable grid button.
    private void groupShortcuts(ViewGroup frame, boolean dark, float dp) {
        View host = frame.getChildAt(0);
        if (!(host instanceof ViewGroup) || !QQChatLayout.GROUP_SHORTCUTS.equals(host.getClass().getName())) return;
        View panel = ((ViewGroup) host).getChildAt(0);
        if (!(panel instanceof ViewGroup) || !panel.isShown()) return;
        ViewGroup group = (ViewGroup) panel;
        View list = group.getChildAt(0), menu = group.getChildAt(1);
        if (!(list instanceof ViewGroup) || !"androidx.recyclerview.widget.RecyclerView".equals(list.getClass().getName())
                || !(menu instanceof ImageView) || !menu.isClickable()) return;
        for (int i = 2; i < group.getChildCount(); i++) {
            View fade = group.getChildAt(i);
            if (fade.getClass() == View.class && !fade.isClickable() && fade.getWidth() > 0
                    && fade.getWidth() <= 24 * dp && fade.getHeight() == list.getHeight()
                    && fade.getTop() == list.getTop() && (fade.getRight() == list.getRight()
                    || fade.getLeft() == list.getLeft())) hide(fade, null);
        }
        // Keep the standalone menu glyph legible as messages pass behind it.
        fill(menu, true, dark, dp);
        ViewGroup items = (ViewGroup) list;
        for (int i = 0; i < items.getChildCount(); i++) {
            View item = items.getChildAt(i);
            if (item instanceof android.widget.LinearLayout && item.isClickable()) fill(item, true, dark, dp);
        }
    }

    // QQ includes the glyph in the background drawable itself. Multiply
    // the composited tile so the native icon, mask and pressed state survive.
    private void shadeIcon(View view) {
        for (PanelIcon icon : panelIcons) {
            if (icon.view == view) {
                icon.used = true;
                return;
            }
        }
        if (view.getLayerType() == View.LAYER_TYPE_NONE && view.isHardwareAccelerated()) {
            panelIcons.add(new PanelIcon(view));
        }
    }

    private static final class PanelIcon {
        final View view;
        boolean used = true;

        PanelIcon(View view) {
            this.view = view;
            Paint paint = new Paint();
            paint.setColorFilter(new PorterDuffColorFilter(0xffe0e8f3, PorterDuff.Mode.MULTIPLY));
            view.setLayerType(View.LAYER_TYPE_HARDWARE, paint);
        }

        void restore() {
            if (view.getLayerType() == View.LAYER_TYPE_HARDWARE) view.setLayerType(View.LAYER_TYPE_NONE, null);
        }
    }

    private void fill(View view, boolean chip, boolean dark, float dp) {
        for (Fill fill : fills) {
            if (fill.view == view) {
                fill.update(dark);
                return;
            }
        }
        if (!chip && view.getBackground() == null) return;
        Fill fill = new Fill(view, chip, dp);
        fills.add(fill);
        fill.update(dark);
    }

    private static final class Fill {
        final View view;
        final GradientDrawable shape;
        final int stroke;
        boolean used, night, initialized;
        Drawable original;

        Fill(View view, boolean chip, float dp) {
            this.view = view;
            stroke = Math.max(1, Math.round(.6f * dp));
            shape = chip ? new GradientDrawable() : null;
            if (chip) shape.setCornerRadius(16 * dp);
        }

        void update(boolean dark) {
            used = true;
            if (shape != null && (!initialized || night != dark)) {
                initialized = true;
                night = dark;
                shape.setColor(dark ? 0xb8333b46 : 0xb8dfe7f1);
                shape.setStroke(stroke, dark ? 0x32ffffff : 0xbaffffff);
            }
            if (view.getBackground() != shape) {
                original = view.getBackground();
                ViewGeom.replaceBackground(view, shape);
            }
        }

        void restore() {
            if (view.getBackground() == shape) ViewGeom.replaceBackground(view, original);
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
        for (Fill fill : fills) fill.restore();
        fills.clear();
        for (PanelIcon icon : panelIcons) icon.restore();
        panelIcons.clear();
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
