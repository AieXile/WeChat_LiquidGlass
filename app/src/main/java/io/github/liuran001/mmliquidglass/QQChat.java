package io.github.liuran001.mmliquidglass;

import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.Animation;
import android.widget.EditText;
import android.widget.RelativeLayout;
import android.widget.TextView;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.WeakHashMap;

// QQ replaces AIO fragments without necessarily resuming SplashActivity again.
final class QQChat implements View.OnAttachStateChangeListener, ViewTreeObserver.OnPreDrawListener,
        ViewTreeObserver.OnGlobalLayoutListener {
    private static final int WATCHER = 0x7f5a000b;
    private static final int TOUCH = 0x7f5a000d;
    private static Class<?> touchClass;
    private static int nextPage;
    private static final WeakHashMap<View, Boolean> windows = new WeakHashMap<>();

    private static final QQChatLayout.Tree<View> TREE = new QQChatLayout.Tree<View>() {
        public String type(View v) { return v.getClass().getName(); }
        public String id(View v) {
            if (v.getId() == View.NO_ID) return "";
            try { return v.getResources().getResourceEntryName(v.getId()); }
            catch (Resources.NotFoundException ignored) { return ""; }
        }
        public boolean visible(View v) { return v.getVisibility() == View.VISIBLE; }
        public int scrollX(View v) { return v.getScrollX(); }
        public boolean alignedEnd(View v) {
            if (!(v.getLayoutParams() instanceof RelativeLayout.LayoutParams)) return false;
            RelativeLayout.LayoutParams params = (RelativeLayout.LayoutParams) v.getLayoutParams();
            int side = v.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL
                    ? RelativeLayout.ALIGN_PARENT_LEFT : RelativeLayout.ALIGN_PARENT_RIGHT;
            return params.getRule(RelativeLayout.ALIGN_PARENT_END) != 0 || params.getRule(side) != 0;
        }
        public boolean wallpaper(View v) { return "com.tencent.mobileqq.vas.nt.AIOBackgroundContainer".equals(type(v)); }
        public int count(View v) { return v instanceof ViewGroup ? ((ViewGroup) v).getChildCount() : 0; }
        public View child(View v, int i) { return ((ViewGroup) v).getChildAt(i); }
    };

    static void watch(View decor) {
        windows.put(decor, Boolean.TRUE);
        if (!GlassConfig.floatingChat) {
            FeatureProbe.watch(decor,CapabilityStore.CHAT,QQChat::recognizesDock);
            return;
        }
        FeatureProbe.stop(decor,CapabilityStore.CHAT);
        QQChat chat = (QQChat) decor.getTag(WATCHER);
        if (chat == null) chat = new QQChat(decor);
        chat.dirty = true;
        decor.invalidate();
    }

    static void refresh(boolean enable) {
        for (View decor : new ArrayList<>(windows.keySet())) {
            if (decor == null || !decor.isAttachedToWindow()) continue;
            QQChat chat = (QQChat) decor.getTag(WATCHER);
            if (enable) watch(decor);
            else {
                if(chat!=null)chat.dispose();
                FeatureProbe.watch(decor,CapabilityStore.CHAT,QQChat::recognizesDock);
            }
        }
    }

    private final View decor;
    private final int inputId;
    private final QQChatLayout<View> views = new QQChatLayout<>(TREE);
    private final QQChatChrome chrome = new QQChatChrome();
    private final ArrayList<Surface> surfaces = new ArrayList<>(4);
    private boolean dirty = true;
    private boolean animating, pendingHide;
    private View root;
    private boolean checkedShortcuts, checkingPlacement;
    private View recoveredShortcuts;
    private QQChatViewport viewport;
    private QQDock dock;
    private QQChatShadows shadows;
    private final int[] position = new int[2];

    private void observeButtons() {
        try {
            Class<?> type = root.getClass();
            if (type != touchClass) {
                Method dispatch = type.getDeclaredMethod("dispatchTouchEvent", MotionEvent.class);
                if (dispatch.getReturnType() != boolean.class) return;
                LiquidGlassModule.hookBefore(dispatch, chain -> {
                    Object tag = ((View) chain.getThisObject()).getTag(TOUCH);
                    if (!(tag instanceof QQChat)) return;
                    QQChat chat = (QQChat) tag;
                    if (chat.dock != null) chat.dock.touch((MotionEvent) chain.getArg(0));
                    for (Surface surface : chat.surfaces) {
                        if (surface.glass instanceof QQChatGlass) {
                            ((QQChatGlass) surface.glass).touch((MotionEvent) chain.getArg(0));
                        }
                    }
                });
                touchClass = type;
                LiquidGlassModule.log(4, "QQ AIO gesture observer installed");
            }
            root.setTag(TOUCH, this);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LiquidGlassModule.logErr("QQ button feedback unavailable", e);
        }
    }

    static int id(View view, String name) {
        return view.getResources().getIdentifier(name, "id", HostApp.QQ.pkg);
    }

    private QQChat(View decor) {
        this.decor = decor;
        inputId = id(decor, "input");
        decor.setTag(WATCHER, this);
        decor.addOnAttachStateChangeListener(this);
        decor.getViewTreeObserver().addOnGlobalLayoutListener(this);
        decor.getViewTreeObserver().addOnPreDrawListener(this);
        HostDiagnostics.record(decor, DiagnosticEvent.QQ_CHAT_WATCH);
    }

    @Override public void onGlobalLayout() { dirty = true; }
    @Override public void onViewAttachedToWindow(View v) {}
    @Override public void onViewDetachedFromWindow(View v) {
        windows.remove(v);
        dispose();
    }

    private void dispose() {
        decor.removeOnAttachStateChangeListener(this);
        ViewTreeObserver observer = decor.getViewTreeObserver();
        if (observer.isAlive()) {
            observer.removeOnGlobalLayoutListener(this);
            observer.removeOnPreDrawListener(this);
        }
        decor.setTag(WATCHER, null);
        releaseShortcuts();
        restore();
    }

    private View findChat() {
        if (root != null && root.isAttachedToWindow() && root.isShown()) return root;
        View input = inputId == 0 ? null : decor.findViewById(inputId);
        if (input != null && input.isShown() && QQChatLayout.EDIT.equals(TREE.type(input))) {
            for (View v = input; v.getParent() instanceof View; v = (View) v.getParent()) {
                if (QQChatLayout.ROOT.equals(TREE.type(v)) && v.isShown()) return v;
            }
        }
        return visibleChat(decor);
    }

    private static View visibleChat(View view) {
        if (view.getVisibility() != View.VISIBLE) return null;
        if (QQChatLayout.ROOT.equals(TREE.type(view))) return view;
        for (int i = 0; i < TREE.count(view); i++) {
            View match = visibleChat(TREE.child(view, i));
            if (match != null) return match;
        }
        return null;
    }

    @Override public boolean onPreDraw() {
        try {
            if (!GlassConfig.floatingChat) {
                dispose();
                return true;
            }
            // FragmentManager can start the exit between pre-draw and draw.
            // Keep the last bound tree intact, including the send outline and
            // the native blur clips, until the outgoing frame has been drawn.
            if (!surfaces.isEmpty() && holdFrame()) {
                dirty = true;
                decor.postInvalidateOnAnimation();
                return true;
            }
            if (dirty || (root != null && (!root.isAttachedToWindow() || !root.isShown()))) {
                dirty = false;
                View current = findChat();
                if (root != current) {
                    releaseShortcuts();
                    restore();
                    root = current;
                    if (root != null) {
                        views.page = "页面#" + ++nextPage + " ";
                        HostDiagnostics.record(root, DiagnosticEvent.QQ_CHAT_FOUND, views.page);
                        ViewTrace.capture(root, DiagnosticEvent.QQ_TREE);
                    }
                }
                if (root != null && !bind()) return false;
            }
            if (!surfaces.isEmpty()) {
                views.updateMessageScroll();
                int notice = chrome.noticeGap(views);
                boolean extended = viewport != null && viewport.update(views, Math.max(0, notice));
                if (!extended && notice > 0) notice = -1;
                // QQ's own night mode can differ from Android's theme.
                View inkSource = views.editor != null ? views.editor
                        : views.muteLabel != null ? views.muteLabel : views.back;
                int ink = inkSource instanceof TextView ? ((TextView) inkSource).getCurrentTextColor() : 0;
                boolean dark = Color.alpha(ink) == 0 ? GlassDialog.night(decor.getContext())
                        : Color.luminance(ink) > .5f;
                chrome.update(views, dark, notice);
                for (Surface surface : surfaces) surface.update(dark);
                if (dock != null) dock.update(dark);
                if (Build.VERSION.SDK_INT >= 31 && shadows != null) shadows.update(dock == null ? 0 : dock.radius());
            }
        } catch (RuntimeException | LinkageError e) {
            dispose();
            HostDiagnostics.record(decor, DiagnosticEvent.QQ_CHAT_LAYOUT, views.page + "预绘制 " + DiagnosticEvent.error(e));
            LiquidGlassModule.logErr("QQ chat layout skipped", e);
        }
        return true;
    }

    private boolean holdFrame() {
        View row = views.row != null ? views.row : views.title;
        if (row == null || !row.isAttachedToWindow()) {
            dirty = true;
            return false;
        }
        boolean hidden = !row.isShown() || !views.messages.isShown()
                || (views.editor != null && !views.editor.isShown())
                || (views.muteLabel != null && !views.muteLabel.isShown());
        // INVISIBLE -> VISIBLE can invalidate without requesting a layout.
        if (views.toolsChanged()) dirty = true;
        if (views.muteRow != null && (views.muteRow.isShown() || views.muteTools.isShown()
                || !views.muteInput.isShown())) dirty = true;
        if (!dirty && !animating && !pendingHide && !hidden) return false;
        // isShown() can still be true for a disappearing child. hasStarted()
        // is false until Android computes the first animation transformation.
        for (View v = row; v != decor && v.getParent() instanceof ViewGroup; v = (View) v.getParent()) {
            Animation motion = v.getAnimation();
            ViewGroup parent = (ViewGroup) v.getParent();
            if ((motion != null && !motion.hasEnded()
                    && QQChatLayout.holdAnimation(motion.getClass().getName(), hidden))
                    || parent.indexOfChild(v) < 0) {
                if (!animating) LiquidGlassModule.log(4, "QQ AIO retaining frame: " + v.getClass().getSimpleName()
                        + " animation=" + (motion == null ? "removed" : motion.getClass().getName()));
                animating = true;
                return true;
            }
        }
        if (animating) {
            LiquidGlassModule.log(4, "QQ AIO transition finished: hidden=" + hidden);
            animating = false;
        }
        if (hidden && !pendingHide) {
            pendingHide = true;
            return true;
        }
        pendingHide = false;
        return false;
    }

    static ViewGroup controls(QQChatLayout<View> views) {
        View anchor = views.row != null ? views.row : views.title;
        for (View v = anchor; v.getParent() instanceof ViewGroup;) {
            v = (View) v.getParent();
            if (QQChatLayout.ROOT.equals(v.getClass().getName())) break;
            if (views.row == null && !v.getClass().getName().contains(".thirdLevel.")) continue;
            if (v.getHeight() > anchor.getHeight() && contains(v, views.title)
                    && contains(v, views.tools) && !contains(v, views.messages)
                    && (views.title != null || views.tools != null
                    || v.getClass().getName().contains(".thirdLevel."))) {
                return (ViewGroup) v;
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

    private void releaseShortcuts() {
        if (recoveredShortcuts != null && recoveredShortcuts.getVisibility() == View.VISIBLE)
            recoveredShortcuts.setVisibility(View.GONE);
        recoveredShortcuts = null;
        checkedShortcuts = checkingPlacement = false;
    }

    // Only correct the initial layout. Let QQ own all subsequent changes
    // (fullscreen, voice, mute, etc.). Never draw a strip over the editor.
    private boolean layoutShortcuts(boolean hasDock) {
        if (recoveredShortcuts != null && (views.tools != recoveredShortcuts || views.fullscreen)) {
            recoveredShortcuts = null;
            checkingPlacement = false;
        }
        if (checkingPlacement) {
            checkingPlacement = false;
            View bar = recoveredShortcuts;
            float dp = bar.getResources().getDisplayMetrics().density;
            bar.getLocationInWindow(position);
            int top = position[1];
            if (hasDock) views.row.getLocationInWindow(position);
            if (!hasDock || QQChatLayout.dockHeight(views.row.getHeight(), top - position[1],
                    bar.getHeight(), bar.getPaddingBottom(), dp) <= views.row.getHeight()) {
                bar.setVisibility(View.GONE);
                recoveredShortcuts = null;
                dirty = true;
                return false;
            }
        }
        if (checkedShortcuts || !hasDock || views.bars + views.hiddenBars == 0) return true;
        checkedShortcuts = true;
        View bar = views.initialShortcutBar();
        if (!(bar instanceof ViewGroup) || bar.getVisibility() != View.GONE
                || views.row.getHeight() <= 0 || views.row.getHeight() > 72 * root.getResources().getDisplayMetrics().density
                || !QQChatMode.simpleTheme(root.getClass().getClassLoader())) return true;
        recoveredShortcuts = bar;
        checkingPlacement = dirty = true;
        bar.setVisibility(View.VISIBLE);
        return false;
    }

    private boolean bind() {
        View row = views.row, editor = views.editor, title = views.title, tools = views.tools;
        View label = views.muteLabel, input = views.muteInput;
        View list = views.messages, wallpaper = views.wallpaper, send = views.send;
        boolean located = views.locate(root);
        String summary = views.page + views.summary();
        HostDiagnostics.record(root, DiagnosticEvent.QQ_LAYOUT, summary + " " + QQChatMode.status());
        if (!(views.back instanceof TextView) || !(views.title instanceof ViewGroup)) views.title = null;
        boolean hasDock = located && views.row.getWidth() > 0 && (views.muteLabel != null
                ? validMutedPanel() : views.editor instanceof EditText && views.send != null);
        if (!layoutShortcuts(hasDock)) return false;
        if (views.fullscreen) {
            if (!surfaces.isEmpty()) restore();
            return true;
        }
        if (!(views.messages instanceof ViewGroup) || (!hasDock && !views.canStyleTitle())) {
            if (views.hasChatContent()) HostDiagnostics.record(root, DiagnosticEvent.QQ_CHAT_LAYOUT, summary);
            restore();
            return true;
        }
        if (!hasDock) {
            views.row = views.editor = views.tools = views.send = null;
            views.muteLabel = views.muteInput = views.muteTools = views.muteRow = null;
        }
        if (!surfaces.isEmpty() && row == views.row && editor == views.editor && title == views.title
                && label == views.muteLabel && input == views.muteInput
                && tools == views.tools && list == views.messages && wallpaper == views.wallpaper
                && send == views.send) return true;
        restore();
        ViewGroup controls = controls(views);
        if (controls == null || (views.tools != null && !(views.tools instanceof ViewGroup))) {
            HostDiagnostics.record(root, DiagnosticEvent.QQ_CHAT_LAYOUT, views.page + (controls == null
                    ? "缺少共同控制层" : HostDiagnostics.type("工具栏", ViewGroup.class, views.tools)));
            return true;
        }
        if(hasDock)HostDiagnostics.observeCapability(root,CapabilityStore.CHAT);
        if (Build.VERSION.SDK_INT >= 31 && controls.isHardwareAccelerated()) shadows = new QQChatShadows(controls);
        if (views.title != null) {
            chrome.rememberTitle(views.title);
            surfaces.add(new Surface(views.title, new QQChatGlass(views, shadows)));
        }
        if (hasDock) bindDock(controls);
        viewport = QQChatViewport.bind((ViewGroup) views.messages, views.page);
        observeButtons();
        DiagnosticEvent event = !hasDock ? DiagnosticEvent.QQ_TITLE_ONLY
                : views.muteLabel != null ? DiagnosticEvent.QQ_MUTED
                : views.title == null ? DiagnosticEvent.CHAT_BOUND : DiagnosticEvent.QQ_CHAT_BOUND;
        HostDiagnostics.record(root, event, views.page + "消息扩展=" + (viewport != null)
                + (recoveredShortcuts != null ? " 简洁模式快捷栏已恢复" : "")
                + (hasDock ? "" : " " + views.summary()));
        LiquidGlassModule.log(4, "QQ AIO bound: title=" + (views.title != null) + " tools="
                + (views.tools != null) + " wallpaper=" + (views.wallpaper != null));
        return true;
    }

    private boolean validMutedPanel() { return validMutedPanel(views,position); }

    private static boolean validMutedPanel(QQChatLayout<View> views,int[] position) {
        View panel = views.row, input = views.muteInput, tools = views.muteTools;
        if(panel==null||input==null||tools==null)return false;
        if (!(views.muteLabel instanceof TextView) || panel.getWidth() != input.getWidth()
                || panel.getWidth() != tools.getWidth() || panel.getLeft() != input.getLeft()
                || panel.getLeft() != tools.getLeft() || views.muteLabel.getHeight() <= 0) return false;
        panel.getLocationInWindow(position);
        int top = position[1];
        views.muteLabel.getLocationInWindow(position);
        int center = position[1] + views.muteLabel.getHeight() / 2;
        input.getLocationInWindow(position);
        int start = position[1];
        tools.getLocationInWindow(position);
        return QQChatLayout.mutedBounds(top, panel.getHeight(), start, start + input.getHeight(),
                position[1], position[1] + tools.getHeight(), center, panel.getResources().getDisplayMetrics().density);
    }

    /** Same native structure/geometry prerequisites as bind(), without touching views. */
    private static boolean recognizesDock(View decor){
        View root=visibleChat(decor);
        if(root==null||!root.isShown())return false;
        QQChatLayout<View> layout=new QQChatLayout<>(TREE);
        boolean found=layout.locate(root);
        if(!found||layout.fullscreen||!(layout.messages instanceof ViewGroup)||layout.row==null||layout.row.getWidth()<=0)return false;
        if(!(layout.back instanceof TextView)||!(layout.title instanceof ViewGroup))layout.title=null;
        boolean dock=layout.muteLabel!=null?validMutedPanel(layout,new int[2]):layout.editor instanceof EditText&&layout.send!=null;
        return dock&&controls(layout)!=null&&(layout.tools==null||layout.tools instanceof ViewGroup);
    }

    private void bindDock(ViewGroup controls) {
        dock = new QQDock(controls, views, shadows);
        surfaces.add(new Surface(controls, dock));
        if (views.muteLabel != null) return;
        clearBackground(views.editor);
        clearBackground(views.row);
        if (views.tools != null) clearBackground(views.tools);
        if (views.row.getParent() instanceof View && views.row.getParent().getParent() instanceof View) {
            View parent = (View) views.row.getParent();
            View container = (View) parent.getParent();
            if (QQChatLayout.INPUT_WRAP.equals(container.getClass().getName())) {
                clearBackground(parent);
                clearBackground(container);
            }
        }
    }

    private void clearBackground(View view) {
        surfaces.add(new Surface(view, new ColorDrawable(Color.TRANSPARENT)));
    }

    private void restore() {
        if (!surfaces.isEmpty()) LiquidGlassModule.log(4, "QQ AIO release: attached="
                + (root != null && root.isAttachedToWindow()) + " row=" + (views.row != null)
                + " list=" + (views.messages != null));
        animating = pendingHide = false;
        if (root != null && root.getTag(TOUCH) == this) root.setTag(TOUCH, null);
        if (viewport != null) viewport.restore();
        viewport = null;
        if (Build.VERSION.SDK_INT >= 31 && shadows != null) shadows.detach();
        shadows = null;
        chrome.restore();
        for (Surface surface : surfaces) surface.restore();
        surfaces.clear();
        if (dock != null) dock.restore();
        dock = null;
    }

    private static final class Surface {
        final View host;
        final Drawable glass;
        Drawable original;

        Surface(View host, Drawable glass) {
            this.host = host;
            this.glass = glass;
        }

        void update(boolean dark) {
            if (host.getBackground() != glass) {
                original = host.getBackground();
                ViewGeom.replaceBackground(host, glass);
            }
            if (glass instanceof QQChatGlass) ((QQChatGlass) glass).update(dark);
        }

        void restore() {
            if (glass instanceof QQChatGlass) ((QQChatGlass) glass).restore();
            // A theme change can install a new native background before detach.
            if (host.getBackground() == glass) ViewGeom.replaceBackground(host, original);
        }
    }
}
