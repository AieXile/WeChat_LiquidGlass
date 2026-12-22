package io.github.liuran001.mmliquidglass;

import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.StateListDrawable;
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
    private final PopupWindow popup;
    private final View content, host;
    private final ArrayList<Runnable> undo = new ArrayList<>();

    static void install() {
        for (String name : new String[]{"showAtLocation", "showAsDropDown"}) {
            try {
                LiquidGlassModule.hookAfter(PopupWindow.class.getMethod(name, View.class,
                        int.class, int.class, int.class), chain -> {
                    if (!GlassConfig.floatingChat && !GlassConfig.floatingTabs) return;
                    View anchor = (View) chain.getArg(0);
                    PopupWindow popup = (PopupWindow) chain.getThisObject();
                    View view = popup.getContentView();
                    if (anchor != null && view != null && view.getTag(TAG) == null && view instanceof ViewGroup
                            && anchor.getRootView() != view.getRootView()) {
                        new WeChatMenus(popup, view, anchor.getRootView());
                    }
                });
            } catch (ReflectiveOperationException | RuntimeException e) {
                LiquidGlassModule.logErr("popup style unavailable", e);
            }
        }
    }

    private WeChatMenus(PopupWindow popup, View content, View host) {
        this.popup = popup;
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
        int label = WeChatLayout.id(content, "obc");
        int divider = WeChatLayout.id(content, "d21");
        for (View item : items) {
            // Obfuscated popup adapter names change. Verify the direct rows
            // against the home menu layout before styling an unknown adapter.
            if (!chat && !card.getClass().getSimpleName().equals("z3")
                    && (item.getParent() != card || !(item.findViewById(divider) instanceof ImageView))) return false;
            if (!(item.findViewById(label) instanceof TextView)
                    || collectIcons(item, (TextView) item.findViewById(label)).isEmpty()) return false;
        }

        boolean dark = WeChatLayout.night(content);
        float dp = card.getResources().getDisplayMetrics().density;
        // The adapter can replace the drawable after the row has been laid out.
        // Re-apply the tint before every draw so a later bind cannot restore a
        // white icon in light mode.
        IdentityHashMap<View, Boolean> styled = new IdentityHashMap<>();
        IdentityHashMap<TextView, ColorStateList> textStates = new IdentityHashMap<>();
        IdentityHashMap<ImageView, IconState> iconStates = new IdentityHashMap<>();
        ViewTreeObserver.OnPreDrawListener refresh = () -> {
            items.clear();
            collect(card, row.getId(), items);
            for (int i = 0; i < items.size(); i++) {
                View item = items.get(i);
                View title = item.findViewById(label);
                if (!(title instanceof TextView)) continue;
                TextView text = (TextView) title;
                ArrayList<ImageView> icons = collectIcons(item, text);
                if (icons.isEmpty()) continue;
                if (!styled.containsKey(item)) {
                    styled.put(item, true);
                    styleItem(item, text, icons, chat, dark, dp);
                    if (!chat) hide(item.findViewById(divider));
                }
                applyText(text, ink(text, chat, dark), textStates);
                for (ImageView image : icons) applyIcon(image, ink(text, chat, dark), dark, iconStates);
            }
            return true;
        };
        card.getViewTreeObserver().addOnPreDrawListener(refresh);
        undo.add(() -> {
            if (card.getViewTreeObserver().isAlive()) card.getViewTreeObserver().removeOnPreDrawListener(refresh);
        });
        refresh.onPreDraw();
        if (chat) {
            hide(content.findViewById(WeChatLayout.id(content, "co5")));
            hide(content.findViewById(WeChatLayout.id(content, "co6")));
            hide(card.findViewById(WeChatLayout.id(content, "jgn")));
            // The second divider changes id in every build from 3080 to 3240.
            if (card.getChildCount() == 5 && card.getChildAt(1).getId() == WeChatLayout.id(card, "jgn")
                    && card.getChildAt(2).getId() == WeChatLayout.id(card, "jh5")
                    && card.getChildAt(3).getClass() == View.class
                    && card.getChildAt(4) instanceof android.widget.LinearLayout) {
                hide(card.getChildAt(3));
            }
        } else if (card.getParent() instanceof View) {
            background((View) card.getParent(), null);
        }

        float radius = Math.min(24 * dp, Math.min(card.getWidth(), card.getHeight()) * .38f);
        Drawable surface = null;
        if (Build.VERSION.SDK_INT >= 31 && host.isAttachedToWindow() && host.isHardwareAccelerated()
                && card.isHardwareAccelerated()) {
            try {
                surface = Frost.capture(host, card, radius, dark, dp, undo);
            } catch (RuntimeException e) {
                LiquidGlassModule.logErr("popup blur unavailable", e);
            }
        }
        if (surface == null) surface = new MenuSurface(radius, dark, dp, false);
        boolean clip = card.getClipToOutline();
        float elevation = card.getElevation();
        float popupElevation = popup.getElevation();
        undo.add(() -> {
            card.setClipToOutline(clip);
            card.setElevation(elevation);
            popup.setElevation(popupElevation);
        });
        background(card, surface);
        card.setClipToOutline(true);
        // Draw the edge ourselves. Disable both platform shadow sources so
        // PopupWindow and View elevation cannot stack different halos.
        card.setElevation(0f);
        popup.setElevation(0f);
        return true;
    }

    private void background(View view, Drawable drawable) {
        Drawable old = view.getBackground();
        int l = view.getPaddingLeft(), r = view.getPaddingRight();
        int t = view.getPaddingTop(), b = view.getPaddingBottom();
        undo.add(() -> {
            view.setBackground(old);
            view.setPadding(l, t, r, b);
        });
        view.setBackground(drawable);
        view.setPadding(l, t, r, b);
    }

    private int ink(TextView title, boolean chat, boolean dark) {
        // Leave badges, secondary labels and the press background out of the tint.
        CharSequence text = title.getText();
        boolean delete = chat && ("删除".contentEquals(text) || "刪除".contentEquals(text)
                || "Delete".contentEquals(text));
        return delete ? (dark ? 0xffffa4a4 : 0xff960e20) : (dark ? 0xfff5f5f7 : 0xff16171b);
    }

    private void styleItem(View item, TextView title, ArrayList<ImageView> icons,
                           boolean chat, boolean dark, float dp) {
        int color = ink(title, chat, dark);

        // Chat cells receive pressed state on the wrapper around cg7.
        View target = item;
        if (chat && item.getParent() instanceof ViewGroup) {
            ViewGroup parent = (ViewGroup) item.getParent();
            if (parent.getChildCount() == 1) {
                if (item.isClickable()) background(parent, null);
                else target = parent;
            }
        }
        StateListDrawable states = new StateListDrawable();
        boolean delete = chat && ("删除".contentEquals(title.getText())
                || "刪除".contentEquals(title.getText()) || "Delete".contentEquals(title.getText()));
        color = delete ? 0x20ff4545 : dark ? 0x26ffffff : 0x180e1828;
        int x = Math.round((chat ? 2 : 5) * dp), y = Math.round((chat ? 4 : 2) * dp);
        for (int state : new int[]{android.R.attr.state_pressed, android.R.attr.state_focused,
                android.R.attr.state_hovered}) {
            GradientDrawable highlight = new GradientDrawable();
            highlight.setColor(color);
            highlight.setCornerRadius(16 * dp);
            states.addState(new int[]{state}, new InsetDrawable(highlight, x, y, x, y));
        }
        states.setExitFadeDuration(120);
        background(target, states);
    }

    private void applyText(TextView title, int color, IdentityHashMap<TextView, ColorStateList> states) {
        if (!states.containsKey(title)) {
            ColorStateList old = title.getTextColors();
            states.put(title, old);
            undo.add(() -> title.setTextColor(old));
        }
        title.setTextColor(color);
    }

    private void applyIcon(ImageView icon, int color, boolean dark,
                           IdentityHashMap<ImageView, IconState> states) {
        if (!states.containsKey(icon)) {
            IconState old = new IconState(icon);
            states.put(icon, old);
            undo.add(() -> old.restore(icon));
        }
        // Apply both drawable tint and a layer filter. WeImageView versions
        // differ in which drawing path they use, while the layer filter covers
        // custom path rendering as well.
        icon.setColorFilter(color, PorterDuff.Mode.SRC_IN);
        icon.setImageTintList(ColorStateList.valueOf(color));
        icon.setImageTintMode(PorterDuff.Mode.SRC_IN);
        if (!dark && icon.getLayerType() != View.LAYER_TYPE_SOFTWARE) {
            Paint paint = new Paint();
            paint.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
            icon.setLayerType(View.LAYER_TYPE_SOFTWARE, paint);
        }
    }

    private static ArrayList<ImageView> collectIcons(View root, TextView title) {
        ArrayList<ImageView> result = new ArrayList<>();
        collectIcons(root, title, result);
        return result;
    }

    private static void collectIcons(View view, TextView title, ArrayList<ImageView> result) {
        if (view instanceof ImageView && view != title && view.getVisibility() == View.VISIBLE
                && view.getWidth() > 0 && view.getHeight() > 0) {
            result.add((ImageView) view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectIcons(group.getChildAt(i), title, result);
            }
        }
    }

    private static final class IconState {
        private final ColorFilter colorFilter;
        private final ColorStateList tint;
        private final PorterDuff.Mode tintMode;
        private final int layerType;

        IconState(ImageView image) {
            colorFilter = image.getColorFilter();
            tint = image.getImageTintList();
            tintMode = image.getImageTintMode();
            layerType = image.getLayerType();
        }

        void restore(ImageView image) {
            image.setColorFilter(colorFilter);
            image.setImageTintList(tint);
            image.setImageTintMode(tintMode);
            image.setLayerType(layerType, null);
        }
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

    private static class MenuSurface extends GradientDrawable {
        MenuSurface(float radius, boolean dark, float dp, boolean frosted) {
            setCornerRadius(radius);
            setOrientation(Orientation.TL_BR);
            if (dark) {
                setColors(frosted ? new int[]{0xe62d2e33, 0xd61b1c21}
                        : new int[]{0xff38393e, 0xff242529});
            } else {
                setColors(frosted ? new int[]{0xe6ffffff, 0xcff4f6fb}
                        : new int[]{0xffffffff, 0xfff3f4f7});
            }
            setStroke(Math.max(1, Math.round(.7f * dp)), dark ? 0x3affffff : 0x72ffffff);
        }

        @Override public void getOutline(Outline outline) {
            super.getOutline(outline);
            // The menu owns its rim. No platform drop shadow is used.
            outline.setAlpha(0f);
        }
    }

    // Record the region under this separate popup only once. No bitmap readback.
    @android.annotation.TargetApi(31)
    private static final class Frost extends MenuSurface {
        private final RenderNode node = new RenderNode("LiquidGlass menu");
        private Frost(float radius, boolean dark, float dp) {
            super(radius, dark, dp, true);
        }

        static Frost capture(View host, View card, float radius, boolean dark, float dp, ArrayList<Runnable> undo) {
            Frost frost = new Frost(radius, dark, dp);
            undo.add(frost.node::discardDisplayList);
            int[] origin = new int[2], pos = new int[2];
            host.getLocationOnScreen(origin);
            card.getLocationOnScreen(pos);
            // Include nearby pixels so the blur doesn't smear the card's edge.
            int pad = Math.round(20 * dp);
            int left = Math.min(pad, Math.max(0, pos[0] - origin[0]));
            int top = Math.min(pad, Math.max(0, pos[1] - origin[1]));
            int right = Math.min(card.getWidth() + pad, host.getWidth() + origin[0] - pos[0]);
            int bottom = Math.min(card.getHeight() + pad, host.getHeight() + origin[1] - pos[1]);
            if (pos[0] < origin[0] || pos[1] < origin[1]
                    || right < card.getWidth() || bottom < card.getHeight()) return null;
            frost.node.setPosition(-left, -top, right, bottom);
            RecordingCanvas canvas = frost.node.beginRecording();
            try {
                canvas.translate(origin[0] - pos[0] + left, origin[1] - pos[1] + top);
                host.draw(canvas);
            } finally {
                frost.node.endRecording();
            }
            frost.node.setRenderEffect(GlassMaterial.frost(1.75f * dp));
            return frost;
        }
        @Override public void draw(Canvas canvas) {
            if (canvas.isHardwareAccelerated()) canvas.drawRenderNode(node);
            super.draw(canvas);
        }
    }
}
