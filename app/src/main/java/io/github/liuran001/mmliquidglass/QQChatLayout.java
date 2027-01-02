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
    static final String NOTICES = "com.tencent.mobileqq.aio.notification.list.AIONotificationScrollLayout";
    static final String NOTICE_BLUR = "com.tencent.mobileqq.aio.notification.background.AIONotificationBlurView";
    static final String NOTICE_ITEM = "com.tencent.mobileqq.aio.notification.list.AIONotificationItemView";
    private static final String FRAME = "android.widget.FrameLayout";
    private static final String LINEAR = "android.widget.LinearLayout";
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

    // -1 leaves QQ in charge. Zero is a real overlay, including when our
    // taller title extends a few dp into the native list.
    static int noticeGap(int titleBottom, int listTop, int cardTop, int cardHeight, float dp) {
        int gap = listTop - titleBottom;
        if (cardHeight <= 0 || cardHeight > 88 * dp || Math.abs(cardTop - titleBottom) > 3 * dp
                || gap < -24 * dp || gap > cardHeight + 16 * dp) return -1;
        return Math.max(0, gap);
    }

    static boolean mutedBounds(int top, int height, int inputTop, int inputBottom,
                               int toolTop, int toolBottom, int labelCenter, float dp) {
        return height >= 36 * dp && height <= 132 * dp && inputBottom > inputTop && toolBottom > toolTop
                && Math.abs(top - inputTop) <= 2 * dp && Math.abs(inputBottom - toolTop) <= 2 * dp
                && Math.abs(top + height - toolBottom) <= 2 * dp
                && Math.abs(labelCenter - top - height / 2) <= 4 * dp;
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
        int scrollX(V view);
        int count(V view);
        V child(V view, int index);
    }

    V messages, title, back, menu, row, editor, send, tools, wallpaper, effect, expand;
    V noticeBlur, noticeList;
    V muteLabel, muteInput, muteTools, muteRow;
    private V toolParent, hiddenTools;
    boolean fullscreen, compactRow;
    int editors, lists, bars, titles, notices, hiddenBars;
    String page = "";
    private String mismatch;

    // QQ can change visibility without dispatching a global layout.
    boolean toolsChanged() {
        return (tools != null && !tree.visible(tools))
                || (hiddenBars == 1 && tree.visible(hiddenTools));
    }

    // 17260 / 17600 simple UI can start with a normal editor, but a GONE
    // strip containing all five native buttons. Require the same control layer.
    V initialShortcutBar() {
        if (!canStyleTitle() || compactRow || editor == null || send == null || !tree.visible(send)
                || editors != 1 || bars != 0 || hiddenBars != 1 || plus != null || toolParent == null
                || !tree.type(toolParent).contains(".thirdLevel.")) return null;
        int images = 0;
        for (int i = 0; i < tree.count(hiddenTools); i++) {
            V child = tree.child(hiddenTools, i);
            if (tree.visible(child) && "android.widget.ImageView".equals(tree.type(child))) images++;
        }
        if (images < 3) return null;
        for (int i = 0; i < tree.count(toolParent); i++) {
            V wrap = tree.child(toolParent, i);
            if (!tree.visible(wrap)) continue;
            V inner = onlyChild(wrap, INPUT_WRAP);
            if (inner == null || !LINEAR.equals(tree.type(inner))) continue;
            for (int j = 0; j < tree.count(inner); j++) {
                if (tree.child(inner, j) == row) return hiddenTools;
            }
        }
        return null;
    }

    String summary() {
        return "输入候选=" + editors + " 行=" + (row == null ? "未匹配" : muteLabel != null ? "禁言提示"
                : compactRow ? "LinearLayout" : "ConstraintLayout")
                + " 发送=" + (send != null) + " 消息列表=" + lists + " 顶栏=" + titles
                + " 工具栏=" + bars + " 隐藏=" + hiddenBars + " 通知=" + notices
                + " 卡片匹配=" + (noticeList != null) + " 背景层=" + blurLayers.size()
                + " 全屏=" + fullscreen + " 冲突=" + ambiguous
                + (messages == null ? " 缺少=" + LIST : "")
                + (row != null ? "" : mismatch != null ? " " + mismatch : " 缺少=input/" + EDIT);
    }
    private V plus;
    final ArrayList<V> panelIcons = new ArrayList<>();
    final ArrayList<V> blurLayers = new ArrayList<>(2);
    private boolean multipleTitles, multipleTools, multiplePanels, ambiguous;
    private final Tree<V> tree;

    QQChatLayout(Tree<V> tree) { this.tree = tree; }

    // getLocationInWindow includes ancestor scrolling and view translation.
    // Calling child.draw(canvas) directly skips the parent's -child.scrollX.
    static int messageX(int windowX, int originX, int scrollX) {
        return windowX - originX - scrollX;
    }

    private int[] rowOffsets = new int[16];
    private int previousCount;
    boolean messageScrollChanged;

    // Extra layout space keeps rows above the viewport attached. The one
    // crossing the top edge is not necessarily child 0. Keep no row references.
    void updateMessageScroll() {
        int count = tree.count(messages);
        if (count > rowOffsets.length) rowOffsets = java.util.Arrays.copyOf(rowOffsets, count + 8);
        messageScrollChanged = false;
        for (int i = 0; i < Math.max(count, previousCount); i++) {
            int offset = i < count ? tree.scrollX(tree.child(messages, i)) : 0;
            if (rowOffsets[i] != offset) {
                messageScrollChanged = true;
                rowOffsets[i] = offset;
            }
        }
        previousCount = count;
    }

    boolean locate(V root) {
        messages = title = back = menu = row = editor = send = tools = wallpaper = plus = null;
        effect = expand = null;
        muteLabel = muteInput = muteTools = muteRow = toolParent = hiddenTools = null;
        fullscreen = compactRow = false;
        mismatch = null;
        editors = lists = bars = titles = notices = hiddenBars = 0;
        noticeBlur = noticeList = null;
        blurLayers.clear();
        panelIcons.clear();
        multipleTitles = multipleTools = multiplePanels = ambiguous = false;
        if (!ROOT.equals(tree.type(root))) return false;
        visit(root, null);
        if (multipleTools) tools = null;
        if (notices != 1) noticeBlur = noticeList = null;
        if (!ambiguous && !multiplePanels && plus != null) collectPanelIcons(plus);
        if (multipleTitles || back == null || menu == null) title = null;
        if (canStyleTitle() && row == null && editors == 0 && bars == 0 && hiddenBars == 1
                && toolParent != null && tree.type(toolParent).contains(".thirdLevel.")) findMutedRow();
        return !ambiguous && messages != null && row != null;
    }

    // QQ may preload an empty AIOGestureLayout on the home page. It is not yet
    // evidence of a broken chat. Preserve diagnostics for partially matched chats.
    boolean hasChatContent() {
        return editors != 0 || lists != 0 || titles != 0 || bars != 0 || hiddenBars != 0
                || notices != 0 || wallpaper != null || plus != null || !blurLayers.isEmpty() || ambiguous;
    }

    boolean canStyleTitle() {
        return !ambiguous && !fullscreen && messages != null && title != null;
    }

    // The native muted panel has no resource name. Only accept a unique
    // sibling of BOTH the hidden shortcut bar and the inactive input pair.
    private void findMutedRow() {
        V input = null, panel = null, label = null, strip = null, hidden = null;
        for (int i = 0; i < tree.count(toolParent); i++) {
            V v = tree.child(toolParent, i);
            if (TOOLS.equals(tree.type(v))) strip = v;
            if (!tree.visible(v)) continue;
            if (INPUT_WRAP.equals(tree.type(v))) {
                if (input != null || (hidden = hiddenInput(v)) == null) return;
                input = v;
                continue;
            }
            V frame = onlyChild(v, FRAME);
            V line = onlyChild(frame, FRAME);
            if (line == null || !LINEAR.equals(tree.type(line)) || tree.count(line) != 2) continue;
            V icon = tree.child(line, 0), text = tree.child(line, 1);
            if (!"android.widget.ImageView".equals(tree.type(icon)) || !tree.visible(icon)
                    || !"android.widget.TextView".equals(tree.type(text)) || !tree.visible(text)) continue;
            if (panel != null) return;
            panel = v;
            label = text;
        }
        if (input == null || panel == null || strip == null) return;
        row = panel;
        muteLabel = label;
        muteInput = input;
        muteTools = strip;
        muteRow = hidden;
    }

    private V hiddenInput(V wrap) {
        V inner = onlyChild(wrap, INPUT_WRAP);
        if (inner == null || !LINEAR.equals(tree.type(inner))) return null;
        V found = null;
        for (int i = 0; i < tree.count(inner); i++) {
            V v = tree.child(inner, i);
            if (!"androidx.constraintlayout.widget.ConstraintLayout".equals(tree.type(v))) continue;
            if (found != null || tree.visible(v)) return null;
            int fields = 0, buttons = 0;
            for (int j = 0; j < tree.count(v); j++) {
                V child = tree.child(v, j);
                if (EDIT.equals(tree.type(child)) && "input".equals(tree.id(child))) fields++;
                if (SEND.equals(tree.type(child)) && "send_btn".equals(tree.id(child))) buttons++;
            }
            if (fields != 1 || buttons != 1) return null;
            found = v;
        }
        return found;
    }

    private V onlyChild(V v, String type) {
        if (v == null || tree.count(v) != 1 || !type.equals(tree.type(v))) return null;
        V child = tree.child(v, 0);
        return tree.visible(child) ? child : null;
    }

    V noticeItem() {
        V item = onlyChild(noticeList, "androidx.recyclerview.widget.RecyclerView");
        return item != null && NOTICE_ITEM.equals(tree.type(item)) ? item : null;
    }

    V noticeCard() {
        V root = onlyChild(noticeItem(), NOTICE_ITEM);
        if (root == null || !FRAME.equals(tree.type(root)) || tree.count(root) != 2
                || !FRAME.equals(tree.type(tree.child(root, 0)))) return null;
        V body = tree.child(root, 1);
        if (!FRAME.equals(tree.type(body)) || !tree.visible(body)) return null;
        // The backing View can be GONE. Keep the content and last press mask.
        int content = 0;
        for (int i = 0; i < tree.count(body); i++) {
            V child = tree.child(body, i);
            if ("android.widget.RelativeLayout".equals(tree.type(child)) && tree.visible(child)) content++;
            else if (!"android.view.View".equals(tree.type(child))) return null;
        }
        return content == 1 ? body : null;
    }

    private void visit(V v, V parent) {
        if (ambiguous) return;
        String type = tree.type(v);
        if (!tree.visible(v)) {
            if (TOOLS.equals(type)) {
                hiddenBars++;
                hiddenTools = v;
                toolParent = parent;
            }
            return;
        }
        if (tree.wallpaper(v)) {
            if (wallpaper != null) ambiguous = true;
            wallpaper = v;
        } else if (BLUR.equals(type)) {
            blurLayers.add(v);
        } else if (NOTICES.equals(type)) {
            notices++;
            // QQ 9c/9e and 9h/9j keep the card RecyclerView separate from the blur.
            if (tree.count(v) != 2) return;
            V blur = tree.child(v, 0), body = tree.child(v, 1);
            V cards = firstChild(body, "android.widget.RelativeLayout");
            if (!NOTICE_BLUR.equals(tree.type(blur)) || cards == null || !tree.visible(body)
                    || !"androidx.recyclerview.widget.RecyclerView".equals(tree.type(cards))
                    || !tree.visible(cards)) return;
            noticeBlur = blur;
            noticeList = cards;
        } else if (LIST.equals(type)) {
            lists++;
            if (messages != null) ambiguous = true;
            messages = v;
        } else if (TITLE.equals(type)) {
            titles++;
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
            bars++;
            if (tools != null) multipleTools = true;
            tools = v;
        } else if (EDIT.equals(type)) {
            editors++;
            if (!"input".equals(tree.id(v))) {
                if (mismatch == null) mismatch = "AIOEditText 资源名不匹配，预期=input";
                return;
            }
            if (!inputRow(parent, v)) return;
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
        if (!compact && !"androidx.constraintlayout.widget.ConstraintLayout".equals(tree.type(parent))) {
            mismatch = "输入父层预期=ConstraintLayout/LinearLayout 实际=" + tree.type(parent);
            return false;
        }
        V found = null;
        String actual = "缺失";
        for (int i = 0, n = tree.count(parent); i < n; i++) {
            V child = tree.child(parent, i);
            if (child == field) continue;
            if (EDIT.equals(tree.type(child)) && "input".equals(tree.id(child))) {
                mismatch = "同一输入行有多个 input";
                return false;
            }
            if (compact) {
                if (!"android.widget.FrameLayout".equals(tree.type(child)) || tree.count(child) != 1) continue;
                child = tree.child(child, 0);
            }
            if (!SEND.equals(tree.type(child))) {
                if ("send_btn".equals(tree.id(child))) actual = tree.type(child);
                continue;
            }
            if (!"send_btn".equals(tree.id(child))) continue;
            if (found != null) {
                mismatch = "同一输入行有多个 send_btn";
                return false;
            }
            found = child;
        }
        if (found == null) {
            mismatch = "send_btn 预期=" + SEND + " 实际=" + actual;
            return false;
        }
        send = found;
        compactRow = compact;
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
