package io.github.liuran001.mmliquidglass;

import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RelativeLayout;

/** Clear the native backing and divider without changing the tips cards. */
final class CallBanner {
    private static final String TIPS = "com.tencent.mm.ui.tipsbar.ChatTipsBarGroup";
    private static final String LIST = "com.tencent.mm.view.recyclerview.MaxHeightWxRecyclerView";
    private final ClearLayer backing = new ClearLayer(), dim = new ClearLayer(), slide = new ClearLayer();
    private final ClearLayer line = new ClearLayer();
    private ViewGroup panel;
    private View cards, scrim, host, transition, divider;
    private boolean clipped;

    void update(View scroll) {
        ViewGroup tips = null;
        if (scroll != null && scroll.getParent() instanceof ViewGroup) {
            ViewGroup host = (ViewGroup) scroll.getParent();
            for (int i = 0; i < host.getChildCount(); i++) {
                View child = host.getChildAt(i);
                if (child instanceof ViewGroup && TIPS.equals(child.getClass().getName())) {
                    tips = (ViewGroup) child;
                    break;
                }
            }
        }
        if (panel != tips || (cards != null && !cards.isAttachedToWindow())) restore();
        if (tips == null) return;
        panel = tips;
        if (cards == null) {
            cards = findList(tips, 3);
            if (cards == null || !(cards.getParent() instanceof RelativeLayout)) return;
            host = (View) cards.getParent();
            // The full-screen sibling still handles taps outside the expanded list.
            scrim = sibling("ow1");
            transition = sibling("ovv");
            divider = findDivider();
        }
        beforeDraw();
    }

    private View findDivider() {
        // WeChat toggles this 1px rule below the list during expand/collapse.
        // The inset shadow and expand button also use BELOW on the same list.
        View view = host.findViewById(WeChatLayout.id(host, "ovu"));
        if (view == null || view.getClass() != View.class || view.getParent() != host
                || !(view.getLayoutParams() instanceof RelativeLayout.LayoutParams)) return null;
        RelativeLayout.LayoutParams params = (RelativeLayout.LayoutParams) view.getLayoutParams();
        return params.width == ViewGroup.LayoutParams.MATCH_PARENT && params.height == 1
                && params.getRule(RelativeLayout.BELOW) == cards.getId() ? view : null;
    }

    private View sibling(String id) {
        View view = panel.findViewById(WeChatLayout.id(panel, id));
        return view != null && view.getClass() == View.class
                && view.getParent() == host.getParent() ? view : null;
    }

    private static View findList(ViewGroup group, int depth) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (LIST.equals(child.getClass().getName())) return child;
            if (depth > 0 && child instanceof ViewGroup) {
                View found = findList((ViewGroup) child, depth - 1);
                if (found != null) return found;
            }
        }
        return null;
    }

    void beforeDraw() {
        if (host == null) return;
        if (cards.getParent() != host || !host.isAttachedToWindow()) {
            restore();
            return;
        }
        if (panel.getWidth() == 0 || host.getWidth() != panel.getWidth()) return;
        // On 3220 the same container is reused from a collapsed pin (158 px)
        // for a taller call. Its old outline can crop the entire member tray.
        if (host.getClipToOutline()) {
            clipped = true;
            host.setClipToOutline(false);
        }
        backing.hide(host.getBackground());
        if (divider != null) line.hide(divider.getBackground());
        if (scrim != null) dim.hide(scrim.getBackground());
        if (transition != null) slide.hide(transition.getBackground());
    }

    // The collapse animation changes drawable type, color and alpha. A filter
    // keeps those native transitions intact without exposing intermediate grays.
    private static final class ClearLayer {
        private final ColorFilter clear = new PorterDuffColorFilter(Color.TRANSPARENT, PorterDuff.Mode.SRC_IN);
        private Drawable current;
        private ColorFilter original;

        void hide(Drawable bg) {
            if (bg != current) restore();
            if (!(bg instanceof ColorDrawable || bg instanceof GradientDrawable)
                    || bg.getColorFilter() == clear) return;
            current = bg.mutate();
            original = current.getColorFilter();
            current.setColorFilter(clear);
        }

        void restore() {
            if (current != null && current.getColorFilter() == clear) current.setColorFilter(original);
            current = null;
            original = null;
        }
    }

    void restore() {
        backing.restore();
        line.restore();
        dim.restore();
        slide.restore();
        if (clipped && host != null) host.setClipToOutline(true);
        clipped = false;
        panel = null;
        host = cards = scrim = transition = divider = null;
    }
}
