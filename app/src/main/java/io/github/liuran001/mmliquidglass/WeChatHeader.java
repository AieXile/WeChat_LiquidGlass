package io.github.liuran001.mmliquidglass;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;
import java.util.ArrayList;

// Observe the native RelativeLayout's dispatch. It still owns focus, click and long press.
final class WeChatHeader extends Drawable implements View.OnAttachStateChangeListener,
        ViewTreeObserver.OnPreDrawListener, Runnable {
    private static final int TAG = 0x7f5a000a;
    private final ViewGroup bar;
    private final View actions;
    private final View up;
    private final View arrow, unread;
    private final Drawable original;
    private final int left, right, visibility;
    private final float dp;
    private final Button[] keys;
    private final ArrayList<ViewGroup> clipped = new ArrayList<>();
    private View toolbarContainer;
    private float oldZ;
    private android.view.ViewOutlineProvider oldOutline;

    private final ScrollEdge edge;
    private final KyantGlassRenderer renderer;
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Button pressed;
    private long lastFrame;
    private boolean scheduled, restored, hidden;

    static void home(View root) {
        View bar = root.findViewById(WeChatLayout.id(root, "hb"));
        if (!(bar instanceof RelativeLayout) || bar.getTag(TAG) != null) return;
        View actions = bar.findViewById(WeChatLayout.id(bar, "coy"));
        if (!(actions instanceof ViewGroup) || ((ViewGroup) actions).getChildCount() != 2) return;
        View search = actions.findViewById(WeChatLayout.id(bar, "jha"));
        View add = actions.findViewById(WeChatLayout.id(bar, "jga"));
        if (search == null || add == null || !search.isClickable() || !add.isClickable()) return;
        new WeChatHeader((ViewGroup) bar, actions, null, null, search, add, null, null);
    }

    static WeChatHeader chat(View root, View wallpaper, ViewGroup list) {
        if (root == null || !root.getClass().getName().equals("com.tencent.mm.pluginsdk.ui.chat.ChattingUILayout")) return null;
        View bar = root.findViewById(WeChatLayout.id(root, "cob"));
        // Search opens a standalone ChattingUI. Its toolbar is a sibling of the
        // content, so only consider the action bar of the nearest AppCompat host.
        if (bar == null) {
            for (View v = root; v.getParent() instanceof ViewGroup;) {
                ViewGroup host = (ViewGroup) v.getParent();
                if (host.getClass().getName().equals("androidx.appcompat.widget.ActionBarOverlayLayout")) {
                    View container = WeChatLayout.unique(host, "androidx.appcompat.widget.ActionBarContainer");
                    if (container != null && container.getParent() == host && container.isShown()) {
                        bar = container.findViewById(WeChatLayout.id(root, "cob"));
                    }
                    break;
                }
                v = host;
            }
        }
        if (!(bar instanceof RelativeLayout) || bar.getLayoutDirection() != View.LAYOUT_DIRECTION_LTR) return null;
        View up = bar.findViewById(WeChatLayout.id(bar, "actionbar_up_indicator"));
        View more = bar.findViewById(WeChatLayout.id(bar, "fq"));
        View actions = bar.findViewById(WeChatLayout.id(bar, "coz"));
        if (up == null || !up.isClickable() || !(up.getParent() instanceof View)
                || !(more instanceof ImageView) || !more.isClickable() || actions == null
                || !more.isShown() || !up.isShown()) return null;
        View back = up.findViewById(WeChatLayout.id(bar, "a4p"));
        if (!(back instanceof ImageView) || actions.findViewById(more.getId()) != more) return null;
        return new WeChatHeader((ViewGroup) bar, actions, up, back, (View) up.getParent(), actions, wallpaper, list);
    }

    private WeChatHeader(ViewGroup bar, View actions, View up, View arrow, View first, View second,
                         View wallpaper, ViewGroup list) {
        this.bar = bar;
        this.actions = actions;
        this.up = up;
        this.arrow = arrow;
        View badge = up == null ? null : up.findViewById(WeChatLayout.id(bar, "osp"));
        unread = badge instanceof TextView && badge.getParent() == up && arrow.getParent() == up ? badge : null;
        dp = bar.getResources().getDisplayMetrics().density;
        original = bar.getBackground();
        visibility = actions.getVisibility();

        left = up == null ? 0 : up.getPaddingLeft();
        right = up == null ? 0 : up.getPaddingRight();
        if (up != null) {
            // Shift the chevron's ink left without changing the measured button width.
            int inset = Math.round(1.2f * dp);
            up.setPadding(left + inset, up.getPaddingTop(),
                    right + Math.round(14 * dp) - inset, up.getPaddingBottom());
        }
        keys = new Button[]{new Button(first, up == null ? 0 : 14), new Button(second, up == null ? 0 : -10)};
        edge = up != null && Build.VERSION.SDK_INT >= 31 ? new ScrollEdge(bar, wallpaper, list, dp) : null;
        renderer = up != null ? new KyantGlassRenderer(dp) : null;
        for (Button key : keys) {
            for (View v = key.target; v.getParent() instanceof ViewGroup;) {
                ViewGroup parent = (ViewGroup) v.getParent();
                if (parent.getClipChildren()) {
                    clipped.add(parent);
                    parent.setClipChildren(false);
                }
                if (parent.getClass().getName().endsWith(".ActionBarContainer")) {
                    if (toolbarContainer == null) {
                        toolbarContainer = parent;
                        oldZ = parent.getTranslationZ();
                        oldOutline = parent.getOutlineProvider();
                        parent.setOutlineProvider(null);
                        parent.setTranslationZ(oldZ + .01f);
                        if (parent.getParent() instanceof ViewGroup) {
                            ViewGroup root = (ViewGroup) parent.getParent();
                            if (root.getClipChildren()) {
                                clipped.add(root);
                                root.setClipChildren(false);
                            }
                        }
                    }
                    break;
                }
                if (parent.getHeight() > bar.getHeight()*2) break;
                v = parent;
            }
        }
        bar.setTag(TAG, this);
        bar.setBackground(this);
        bar.addOnAttachStateChangeListener(this);
        bar.getViewTreeObserver().addOnPreDrawListener(this);
        onPreDraw();
    }

    private final class Button {
        final View target;
        final GlassButtonInteraction fx = new GlassButtonInteraction();
        final RectF base = new RectF(), glass = new RectF();
        final float[] transform = new float[4], lit = new float[2];
        final float x, y, dx;
        Button(View v, float shift) {
            target = v;
            x = v.getTranslationX();
            y = v.getTranslationY();
            dx = shift * dp;
            target.setTranslationX(x + dx);
        }

        void layout() {
            float cx = target.getLeft() + x + dx + target.getWidth() * .5f;
            for (View v = (View) target.getParent(); v != bar && v.getParent() instanceof View;
                 v = (View) v.getParent()) cx += v.getX();
            // Native home icons have asymmetric padding toward the middle of the pair.
            if (up == null) cx += (target.getLeft() == 0 ? 4 : -4) * dp;
            float cy = bar.getHeight() * .5f;
            float h = Math.min(cy - dp, 21.5f * dp);
            // Match the available height even on compact chat toolbars.
            float w = up == null ? 20 * dp : h;
            if (unread != null && target == keys[0].target && arrow.getWidth() > 0) {
                // Anchor the left cap to the arrow alone. The native badge also
                // carries a trailing margin which is not part of its visible ink.
                cx += up.getX() + (arrow.getRight() + up.getPaddingRight() - target.getWidth()) * .5f;
                if (unread.getVisibility() == View.VISIBLE && unread.getWidth() > 0) {
                    float extra = ChatHeaderGeometry.extension(h, arrow.getRight(), up.getPaddingRight(),
                            unread.getRight(), dp);
                    cx += extra * .5f;
                    w += extra * .5f;
                }
            }
            if (base.left != cx-w || base.top != cy-h || base.right != cx+w || base.bottom != cy+h) {
                invalidateSelf();
            }
            base.set(cx-w,cy-h,cx+w,cy+h);
            update();
        }

        void update() {
            fx.computeTransform(base, dp, glass, transform, lit);
            target.setTranslationX(x + dx + transform[0]);
            target.setTranslationY(y + transform[1]);
            target.setScaleX(transform[2]);
            target.setScaleY(transform[3]);
        }

        void reset() {
            fx.reset();
            target.setTranslationX(x);
            target.setTranslationY(y);
            target.setScaleX(1);
            target.setScaleY(1);
        }
    }

    static void touch(View view, MotionEvent event) {
        Object tag = view.getTag(TAG);
        if (!(tag instanceof WeChatHeader)) return;
        WeChatHeader header = (WeChatHeader) tag;
        if (header.hidden) return;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            header.pressed = null;
            for (Button key : header.keys) {
                if (key.base.contains(event.getX(), event.getY())) header.pressed = key;
            }
        }
        Button key = header.pressed;
        if (key == null) return;
        key.fx.onMotionEvent(event, key.base, view);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) header.pressed = null;
        header.schedule();
    }

    private void schedule() {
        if (scheduled || restored) return;
        scheduled = true;
        bar.postOnAnimation(this);
    }

    @Override public void run() {
        scheduled = false;
        if (restored) return;
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? .016f : Math.min(.05f, (now-lastFrame)*1e-9f);
        lastFrame = now;
        boolean active = false;
        for (Button key : keys) {
            active |= key.fx.step(dt);
            key.update();
        }
        invalidateSelf();
        if (active && bar.isShown() && bar.hasWindowFocus()) {
            schedule();
            return;
        }
        lastFrame = 0;
        if (active) {
            pressed = null;
            for (Button key : keys) {
                key.fx.reset();
                key.update();
            }
        }
    }

    @Override public boolean onPreDraw() {
        if (restored) return true;
        if (up == null) {
            int page = LiquidGlassInstaller.selectedWeChatPage();
            if (page >= 0) hidden = page != 0;
            if (hidden && actions.getVisibility() == View.VISIBLE) actions.setVisibility(View.INVISIBLE);
            if (!hidden && actions.getVisibility() == View.INVISIBLE) actions.setVisibility(visibility);
            if (hidden) return true;
        }
        for (Button key : keys) key.layout();

        if (edge != null && edge.changed()) invalidateSelf();
        return true;
    }

    @Override public void draw(Canvas c) {
        if (up == null) {
            if (original != null) {
                original.setBounds(getBounds());
                original.draw(c);
            }
            if (hidden) return;
            for (Button key : keys) {
                float strength = key.fx.glowAmount();
                if (strength <= .001f) continue;
                glow.setColor(WeChatLayout.night(bar) ? 0x36ffffff : 0x19000000);
                glow.setAlpha(Math.round(glow.getAlpha()*strength));
                c.drawOval(key.glass, glow);
                glow.setShader(new RadialGradient(key.lit[0], key.lit[1], 32*dp,
                        0xaaffffff,0x00ffffff,Shader.TileMode.CLAMP));
                glow.setAlpha(Math.round(190 * strength));
                c.drawOval(key.glass, glow);
                glow.setShader(null);
            }
            return;
        }

        boolean dark = WeChatLayout.night(bar);
        RenderNode source = null;
        int pad = 0;
        if (edge != null && c.isHardwareAccelerated()) {
            source = edge.draw(c, dark);
            pad = edge.pad;
        }
        for (int i = 0; i < keys.length; i++) {
            Button key = keys[i];
            if (key.target.isShown()) renderer.draw(c, i, KyantGlassRenderer.HEADER_BUTTON, source, pad,
                    key.glass, key.glass.height()/2, dark, 0f, key.lit, key.fx.glowAmount());
        }
    }

    boolean attached() {
        return !restored && bar.isAttachedToWindow() && keys[1].target.isAttachedToWindow()
                && keys[0].target.isAttachedToWindow();
    }

    void restore() {
        if (restored) return;
        restored = true;
        bar.removeCallbacks(this);
        bar.removeOnAttachStateChangeListener(this);
        if (bar.getViewTreeObserver().isAlive()) bar.getViewTreeObserver().removeOnPreDrawListener(this);
        bar.setTag(TAG, null);
        if (bar.getBackground() == this) bar.setBackground(original);
        for (Button key : keys) key.reset();
        if (edge != null) edge.detach();
        if (toolbarContainer != null) {
            toolbarContainer.setTranslationZ(oldZ);
            toolbarContainer.setOutlineProvider(oldOutline);
        }
        for (ViewGroup group : clipped) group.setClipChildren(true);
        if (up != null) up.setPadding(left, up.getPaddingTop(), right, up.getPaddingBottom());
        else if (hidden) actions.setVisibility(visibility);
    }

    @Override public void onViewAttachedToWindow(View v) {}
    @Override public void onViewDetachedFromWindow(View v) { restore(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
}
