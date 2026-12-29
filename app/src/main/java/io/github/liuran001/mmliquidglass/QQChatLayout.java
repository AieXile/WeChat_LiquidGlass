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
    static final String INPUT_WRAP = "com.tencent.mobileqq.aio.input.view.InterceptableRelativeLayout";
    static final String SECTIONS = "com.tencent.qqnt.aio.bottombar.sectionbar.view.InterceptTouchEventRecyclerView";
    static final String GROUP_SHORTCUTS = "com.tencent.mobileqq.troop.shortcut.ui.DisableParentInterceptFrameLayout";
    static final String PLUS = "com.tencent.qqnt.pluspanel.ui.PlusPanelContainerGroup";
    static final float SIDE_DP = 12f;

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

    // The stock tool strip already determines the bottom edge. Only match a
    // nearby screen corner, never a gap left by a keyboard or expanded panel.
    static float dockSide(float dp, float corner, float gap) {
        if (gap >= 0 && gap <= 16 * dp && corner - gap >= 26 * dp) {
            return Math.max(8 * dp, gap);
        }
        return SIDE_DP * dp;
    }

    static float dockRadius(float height, float dp, float corner, float gap) {
        float radius = 26 * dp;
        if (gap >= 0 && gap <= 16 * dp && corner > gap) {
            // Equal insets give the glass and screen exactly the same center.
            float inset = (dockSide(dp, corner, gap) + gap) * .5f;
            radius = Math.max(22 * dp, corner - inset);
        }
        return Math.min(height * .5f, radius);
    }

    // Both edges use the same clock. If the IME reverses before settling,
    // start from the last displayed shape, including its fractional pixels.
    static final class DockMotion {
        private static final long DURATION_NS = 240_000_000L;
        private long start;
        private float fromSide, fromRadius, targetSide, targetRadius;
        float side, radius;

        boolean update(long now, float edge, float arc, boolean animate) {
            if (!animate) {
                side = targetSide = edge;
                radius = targetRadius = arc;
                return false;
            }
            if (edge != targetSide || arc != targetRadius) {
                fromSide = side;
                fromRadius = radius;
                targetSide = edge;
                targetRadius = arc;
                start = now;
            }
            if (side == edge && radius == arc) return false;
            if (now - start >= DURATION_NS) {
                side = edge;
                radius = arc;
                return false;
            }
            float t = (now - start) / (float) DURATION_NS;
            float mix = t * t * (3 - 2 * t);
            side = fromSide + (edge - fromSide) * mix;
            radius = fromRadius + (arc - fromRadius) * mix;
            return true;
        }
    }

    // Mirror the caret and arrow about the row center. Keep both clear of
    // the upper corners when the dock follows a large screen radius.
    static float columnInset(float side, float height, float dp, float radius) {
        return side + Math.min(26 * dp, height * .5f)
                + Math.max(0, radius - 26 * dp) * (2f / 3f);
    }

    static float sendHitWidth(int width, float dp) {
        return Math.min(width, 44 * dp);
    }

    static float effectCenter(float sendX, float sendWidth, int effectWidth, float dp, boolean rtl) {
        float separation = (sendWidth + effectWidth) * .5f + dp;
        return rtl ? sendX + separation : sendX - separation;
    }

    static float expandCenterY(int rowHeight, int height, float dp) {
        return Math.min(rowHeight * .5f, Math.max(26 * dp, 10 * dp + height * .5f));
    }

    // Both rows belong to one surface. A keyboard or panel can move the
    // shortcut strip away from the editor mid-frame. Never bridge that gap.
    static int dockHeight(int rowHeight, int toolTop, int toolHeight, int paddingBottom, float dp) {
        if (toolHeight <= 0 || Math.abs(toolTop - rowHeight) > 4 * dp
                || toolHeight - paddingBottom < 16 * dp) return rowHeight;
        return toolTop + toolHeight - Math.max(0, paddingBottom);
    }

    static float toolInset(int width, int count, float dp) {
        return count <= 1 ? 0 : Math.min(18 * dp, Math.max(0, (width - count * 44 * dp) * .5f));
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

    V messages, title, back, menu, row, editor, send, tools, wallpaper, effect, expand;
    boolean fullscreen;
    private V plus;
    final ArrayList<V> panelIcons = new ArrayList<>();
    final ArrayList<V> blurLayers = new ArrayList<>(2);
    private boolean multipleTitles, multipleTools, multiplePanels, ambiguous;
    private final Tree<V> tree;

    QQChatLayout(Tree<V> tree) { this.tree = tree; }

    boolean locate(V root) {
        messages = title = back = menu = row = editor = send = tools = wallpaper = plus = null;
        effect = expand = null;
        fullscreen = false;
        blurLayers.clear();
        panelIcons.clear();
        multipleTitles = multipleTools = multiplePanels = ambiguous = false;
        if (!ROOT.equals(tree.type(root))) return false;
        visit(root, null);
        if (multipleTools) tools = null;
        if (!ambiguous && !multiplePanels && plus != null) collectPanelIcons(plus);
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
        } else if (PLUS.equals(type)) {
            if (plus != null) multiplePanels = true;
            plus = v;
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

    // QQ keeps adjacent pages attached. Only collect the tile under RedTouch,
    // never the badge next to it or the ImageViews in the message list.
    private void collectPanelIcons(V panel) {
        for (int i = 0; i < tree.count(panel); i++) {
            V pager = tree.child(panel, i);
            if (!"com.tencent.mobileqq.widget.QQViewPager".equals(tree.type(pager))) continue;
            for (int j = 0; j < tree.count(pager); j++) {
                V grid = firstChild(tree.child(pager, j), "android.widget.FrameLayout");
                if (grid == null || !"androidx.recyclerview.widget.RecyclerView".equals(tree.type(grid))) continue;
                for (int k = 0; k < tree.count(grid); k++) {
                    V column = firstChild(tree.child(grid, k), "android.widget.RelativeLayout");
                    V badge = firstChild(column, "android.widget.LinearLayout");
                    V icon = firstChild(badge, "com.tencent.mobileqq.tianshu.ui.RedTouch");
                    if (icon != null && "android.widget.ImageView".equals(tree.type(icon))) panelIcons.add(icon);
                }
            }
        }
    }

    private V firstChild(V parent, String type) {
        return parent != null && type.equals(tree.type(parent)) && tree.count(parent) > 0
                ? tree.child(parent, 0) : null;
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
        if (!compact) {
            effect = inlineTool(parent, "android.widget.LinearLayout", "android.widget.ImageButton", "kc");
            expand = inlineTool(parent, "android.widget.RelativeLayout", "android.widget.ImageView", "mx_");
            // Full-screen editing replaces the lower shortcut strip with a
            // toolbar inside the row and reuses the expand icon for collapse.
            for (int i = 0; expand != null && i < tree.count(parent); i++) {
                V child = tree.child(parent, i);
                if (tree.visible(child) && "android.widget.LinearLayout".equals(tree.type(child))
                        && "ttd".equals(tree.id(child))) fullscreen = true;
            }
        }
        return true;
    }

    // QQ 17090 inserts these wrappers lazily. Move the wrapper so the native
    // click target and the icon remain together, even after edits or recycling.
    private V inlineTool(V parent, String wrapper, String iconType, String iconId) {
        V match = null;
        for (int i = 0; i < tree.count(parent); i++) {
            V child = tree.child(parent, i);
            if (!tree.visible(child) || tree.count(child) != 1 || !wrapper.equals(tree.type(child))) continue;
            V icon = tree.child(child, 0);
            if (!iconType.equals(tree.type(icon)) || !iconId.equals(tree.id(icon))) continue;
            if (match != null) return null;
            match = child;
        }
        return match;
    }
}
