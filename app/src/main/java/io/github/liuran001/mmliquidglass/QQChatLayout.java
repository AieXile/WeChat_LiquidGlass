package io.github.liuran001.mmliquidglass;

import java.util.ArrayList;

// Match only within one AIOGestureLayout. Never descend into message cells or
// the wallpaper, which can contain their own editors, buttons and nested lists.
final class QQChatLayout<V> {
    static final String ROOT = "com.tencent.qqnt.aio.widget.AIOGestureLayout";
    static final String LIST = "androidx.recyclerview.widget.AIORecycleView";
    static final String TITLE = "com.tencent.mobileqq.aio.widget.AIOTitleRelativeLayout";
    static final String EDIT = "com.tencent.mobileqq.aio.input.edit.AIOEditText";
    static final String SEND = "com.tencent.mobileqq.aio.input.AIOInputSendBtn";
    static final String TOOLS = "com.tencent.qqnt.aio.shortcutbar.PanelIconLinearLayout";
    static final String MENU = "com.tencent.mobileqq.aio.widget.RedDotImageView";
    static final String BADGE = "com.tencent.mobileqq.aio.widget.QUIBadgeMosaic";
    static final String BLUR = "com.tencent.qui.quiblurview.QQBlurViewWrapper";
    static final float INPUT_SIDE_DP = 8f, INPUT_GAP_DP = 3f;

    // In both supported builds SplashAIOFragment's entrance factory returns
    // e/i and the exit factory returns m/k. Only exits reuse the last frame.
    static boolean holdAnimation(String type, boolean hidden) {
        if ("com.tencent.mobileqq.anim.aio.e".equals(type)
                || "com.tencent.mobileqq.anim.aio.i".equals(type)) return false;
        return hidden || "com.tencent.mobileqq.anim.aio.m".equals(type)
                || "com.tencent.mobileqq.anim.aio.k".equals(type);
    }

    static boolean matchesHeight(int measured, int expected, int original, int tolerance) {
        return Math.abs(measured - expected) <= tolerance
                || (original > 0 && Math.abs(measured - original) <= tolerance);
    }

    static float radius(float height, float dp) {
        return Math.min(24 * dp, height * .5f);
    }

    static float sendCenter(int width, int height, float dp, boolean rtl) {
        float inset = INPUT_SIDE_DP * dp + radius(height - 2 * INPUT_GAP_DP * dp, dp);
        return rtl ? inset : width - inset;
    }

    // Clamp the scaled visible bounds, not the original touch target.
    static float limitDrag(float delta, float start, float end, float min, float max) {
        if (end - start > max - min) return (min + max - start - end) * .5f;
        return Math.max(min - start, Math.min(delta, max - end));
    }

    interface Tree<V> {
        String type(V view);
        String id(V view);
        boolean visible(V view);
        boolean alignedEnd(V view);
        boolean wallpaper(V view);
        int count(V view);
        V child(V view, int index);
    }

    V messages, title, back, menu, row, editor, send, tools, wallpaper;
    final ArrayList<V> blurLayers = new ArrayList<>(2);
    private boolean multipleTitles, multipleTools, ambiguous;
    private final Tree<V> tree;

    QQChatLayout(Tree<V> tree) { this.tree = tree; }

    boolean locate(V root) {
        messages = title = back = menu = row = editor = send = tools = wallpaper = null;
        blurLayers.clear();
        multipleTitles = multipleTools = ambiguous = false;
        if (!ROOT.equals(tree.type(root))) return false;
        visit(root, null);
        if (multipleTools) tools = null;
        if (multipleTitles || back == null || menu == null) title = null;
        return !ambiguous && messages != null && row != null;
    }

    private void visit(V v, V parent) {
        if (ambiguous || !tree.visible(v)) return;
        String type = tree.type(v);
        if (tree.wallpaper(v)) {
            if (wallpaper != null) ambiguous = true;
            wallpaper = v;
        } else if (BLUR.equals(type)) {
            blurLayers.add(v);
        } else if (LIST.equals(type)) {
            if (messages != null) ambiguous = true;
            messages = v;
        } else if (TITLE.equals(type)) {
            if (title != null) multipleTitles = true;
            title = v;
            // The optional call icon uses the same class. Only the menu is
            // aligned to the parent's end. QQ may append more views at runtime.
            for (int i = 0, n = tree.count(v); i < n; i++) {
                V child = tree.child(v, i);
                if ("ivTitleBtnLeft".equals(tree.id(child))) {
                    if (back != null) multipleTitles = true;
                    back = child;
                } else if (MENU.equals(tree.type(child)) && tree.alignedEnd(child)) {
                    if (menu != null) multipleTitles = true;
                    menu = child;
                }
            }
        } else if (TOOLS.equals(type)) {
            if (tools != null) multipleTools = true;
            tools = v;
        } else if (EDIT.equals(type)) {
            if (!"input".equals(tree.id(v)) || !inputRow(parent, v)) return;
            if (row != null) ambiguous = true;
            row = parent;
            editor = v;
        } else if (parent == null || !ROOT.equals(type)) {
            for (int i = 0, n = tree.count(v); i < n; i++) visit(tree.child(v, i), v);
        }
    }

    // QQ lazily adds inline tools while editing and retains them, even GONE,
    // after clearing the draft. Anchor on the unique native pair, not an index.
    private boolean inputRow(V parent, V field) {
        if (parent == null) return false;
        boolean compact = "android.widget.LinearLayout".equals(tree.type(parent));
        if (!compact && !"androidx.constraintlayout.widget.ConstraintLayout".equals(tree.type(parent))) return false;
        V found = null;
        for (int i = 0, n = tree.count(parent); i < n; i++) {
            V child = tree.child(parent, i);
            if (child == field) continue;
            if (EDIT.equals(tree.type(child)) && "input".equals(tree.id(child))) return false;
            if (compact) {
                if (!"android.widget.FrameLayout".equals(tree.type(child)) || tree.count(child) != 1) continue;
                child = tree.child(child, 0);
            }
            if (!SEND.equals(tree.type(child)) || !"send_btn".equals(tree.id(child))) continue;
            if (found != null) return false;
            found = child;
        }
        if (found == null) return false;
        send = found;
        return true;
    }
}
