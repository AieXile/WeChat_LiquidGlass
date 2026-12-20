package io.github.liuran001.mmliquidglass;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import android.widget.PopupWindow;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.IdentityHashMap;

final class WeChatMenus implements View.OnAttachStateChangeListener, ViewTreeObserver.OnPreDrawListener {
    private static final int TAG = 0x7f5a0009;
    private final View content, host;
    private final ArrayList<Runnable> undo = new ArrayList<>();

    static void install() {
        for (String name : new String[]{"showAtLocation", "showAsDropDown"}) {
            try {
                LiquidGlassModule.hookAfter(PopupWindow.class.getMethod(name, View.class,
                        int.class, int.class, int.class), chain -> {
                    if (!GlassConfig.floatingChat && !GlassConfig.floatingTabs) return;
                    View anchor = (View) chain.getArg(0);
                    View view = ((PopupWindow) chain.getThisObject()).getContentView();
                    if (anchor != null && view != null && view.getTag(TAG) == null && view instanceof ViewGroup
                            && anchor.getRootView() != view.getRootView()) {
                        new WeChatMenus(view, anchor.getRootView());
                    }
                });
            } catch (ReflectiveOperationException | RuntimeException e) {
                LiquidGlassModule.logErr("popup style unavailable", e);
            }
        }
    }

    private WeChatMenus(View content, View host) {
        this.content = content;
        this.host = host;
        content.setTag(TAG, this);
        content.addOnAttachStateChangeListener(this);
        content.getViewTreeObserver().addOnPreDrawListener(this);
    }

    @Override public boolean onPreDraw() {
        content.getViewTreeObserver().removeOnPreDrawListener(this);
        try {
            if (!style()) restore();
        } catch (RuntimeException e) {
            restore();
            LiquidGlassModule.logErr("menu layout skipped", e);
        }
        return true;
    }

    private boolean style() {
        View grid = content.findViewById(WeChatLayout.id(content, "kz_"));
        boolean chat = grid instanceof ViewGroup && grid.findViewById(WeChatLayout.id(content, "jh3")) != null;
        View row = content.findViewById(WeChatLayout.id(content, chat ? "cg7" : "m7g"));
        if (row == null || !(row.getParent() instanceof ViewGroup)) return false;
        if (chat ? !GlassConfig.floatingChat : !GlassConfig.floatingTabs) return false;
        ViewGroup card = chat ? (ViewGroup) grid : (ViewGroup) row.getParent();
        if (!chat && card.getChildCount() != 4) return false;
        if (card.getWidth() <= 0 || card.getHeight() <= 0) return false;
        ArrayList<View> items = new ArrayList<>();
        collect(card, row.getId(), items);
        if (items.size() < (chat ? 2 : 4) || items.size() > 20) return false;
        int label = WeChatLayout.id(content, "obc"), icon = WeChatLayout.id(content, "h5n");
        int divider = WeChatLayout.id(content, "d21");
        for (View item : items) {
            // Obfuscated popup adapter names change. Verify the direct rows
            // against the home menu layout before styling an unknown adapter.
            if (!chat && !card.getClass().getSimpleName().equals("z3")
                    && (item.getParent() != card || !(item.findViewById(divider) instanceof ImageView))) return false;
            if (!(item.findViewById(label) instanceof TextView)
                    || !(item.findViewById(icon) instanceof ImageView)) return false;
        }

        boolean dark = WeChatLayout.night(content);
        int ink = dark ? 0xffe3e3e6 : 0xff19191b;
        float dp = card.getResources().getDisplayMetrics().density;
        // The adapter recreates rows after the popup window measures itself.
        // Observe only this menu and release all layer filters at dismissal.
        IdentityHashMap<View, Integer> layers = new IdentityHashMap<>();
        Paint inkPaint = new Paint();
        inkPaint.setColorFilter(new LightingColorFilter(0, ink));
        ViewTreeObserver.OnPreDrawListener contrast = () -> {
            items.clear();
            collect(card, row.getId(), items);
            for (int i = 0; i < items.size(); i++) {
                View item = items.get(i);
                tintLayer(item, inkPaint, layers);

                if (!chat) {
                    View line = item.findViewById(divider);
                    if (line != null && line.getAlpha() > 0) hide(line);
                }
            }
            return true;
        };
        card.getViewTreeObserver().addOnPreDrawListener(contrast);
        undo.add(() -> {
            if (card.getViewTreeObserver().isAlive()) card.getViewTreeObserver().removeOnPreDrawListener(contrast);
            for (View view : layers.keySet()) view.setLayerType(layers.get(view), null);
        });
        contrast.onPreDraw();
        if (chat) {
            hide(content.findViewById(WeChatLayout.id(content, "co5")));
            hide(card.findViewById(WeChatLayout.id(content, "jgn")));
            // The second divider changes id in every build from 3080 to 3240.
            if (card.getChildCount() == 5 && card.getChildAt(1).getId() == WeChatLayout.id(card, "jgn")
                    && card.getChildAt(2).getId() == WeChatLayout.id(card, "jh5")
                    && card.getChildAt(3).getClass() == View.class
                    && card.getChildAt(4) instanceof android.widget.LinearLayout) {
                hide(card.getChildAt(3));
            }
        } else if (card.getParent() instanceof View) {
            View frame = (View) card.getParent();
            Drawable bg = frame.getBackground();
            undo.add(() -> frame.setBackground(bg));
            frame.setBackground(null);
        }

        float radius = Math.min(dp * (chat ? 30 : 27), card.getHeight() * .39f);
        GradientDrawable surface = new GradientDrawable();
        surface.setCornerRadius(radius);
        surface.setStroke(Math.max(1, Math.round(.55f * dp)), dark ? 0x40ffffff : 0x24141820);
        Drawable previous = card.getBackground();
        boolean clip = card.getClipToOutline();
        float elevation = card.getElevation();
        int l = card.getPaddingLeft(), r = card.getPaddingRight();
        int t = card.getPaddingTop(), b = card.getPaddingBottom();
        undo.add(() -> {
            card.setBackground(previous);
            card.setPadding(l,t,r,b);
            card.setClipToOutline(clip);
            card.setElevation(elevation);
        });
        surface.setColor(dark ? 0xfa303034 : 0xfaffffff);
        card.setBackground(surface);
        card.setPadding(l,t,r,b);
        card.setClipToOutline(true);
        card.setElevation(5 * dp);
        if (Build.VERSION.SDK_INT >= 31 && host.isAttachedToWindow() && host.isHardwareAccelerated()) {
            try {
                Frost.apply(host, card, radius, dark, dp, undo);
            } catch (RuntimeException e) {
                LiquidGlassModule.logErr("popup blur unavailable", e);
            }
        }
        return true;
    }

    private static void tintLayer(View view, Paint paint, IdentityHashMap<View, Integer> layers) {
        if (view == null || layers.containsKey(view)) return;
        layers.put(view, view.getLayerType());
        view.setLayerType(View.LAYER_TYPE_HARDWARE, paint);
    }

    private static void collect(View v, int id, ArrayList<View> items) {
        if (v.getId() == id) items.add(v);
        else if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) v;
            for (int i = 0; i < group.getChildCount(); i++) collect(group.getChildAt(i), id, items);
        }
    }

    private void hide(View v) {
        if (v == null) return;
        float alpha = v.getAlpha();
        undo.add(() -> v.setAlpha(alpha));
        v.setAlpha(0);
    }

    private void restore() {
        content.removeOnAttachStateChangeListener(this);
        if (content.getViewTreeObserver().isAlive()) content.getViewTreeObserver().removeOnPreDrawListener(this);
        content.setTag(TAG, null);
        for (int i = undo.size() - 1; i >= 0; i--) undo.get(i).run();
        undo.clear();
    }

    @Override public void onViewAttachedToWindow(View v) {}
    @Override public void onViewDetachedFromWindow(View v) { restore(); }

    // Record the region under this separate popup only once. No bitmap readback.
    @android.annotation.TargetApi(31)
    private static final class Frost extends GradientDrawable {
        private final RenderNode node = new RenderNode("LiquidGlass menu");
        static void apply(View host, View card, float radius, boolean dark, float dp, ArrayList<Runnable> undo) {
            Frost frost = new Frost();
            int[] origin = new int[2], pos = new int[2];
            host.getLocationOnScreen(origin);
            card.getLocationOnScreen(pos);
            int w = card.getWidth(), h = card.getHeight();
            frost.node.setPosition(0, 0, w, h);
            RecordingCanvas canvas = frost.node.beginRecording(w,h);
            try {
                canvas.translate(origin[0]-pos[0], origin[1]-pos[1]);
                host.draw(canvas);
            } finally {
                frost.node.endRecording();
            }
            frost.node.setRenderEffect(RenderEffect.createBlurEffect(14*dp,14*dp,Shader.TileMode.CLAMP));
            frost.setColor(dark ? 0xd528282c : 0xbfffffff);
            frost.setCornerRadius(radius);
            frost.setStroke(Math.max(1, Math.round(.55f * dp)), dark ? 0x40ffffff : 0x24141820);
            undo.add(frost.node::discardDisplayList);
            card.setBackground(frost);
        }
        @Override public void draw(Canvas canvas) {
            if (canvas.isHardwareAccelerated()) canvas.drawRenderNode(node);
            super.draw(canvas);
        }
    }
}
