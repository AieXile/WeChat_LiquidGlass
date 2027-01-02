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
import android.widget.ListView;
import android.widget.PopupWindow;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.IdentityHashMap;

final class WeChatMenus implements View.OnAttachStateChangeListener, ViewTreeObserver.OnPreDrawListener {
    private static final int TAG = 0x7f5a0009;
    private final PopupWindow popup;
    private final View content, host;
    private final ArrayList<Runnable> undo = new ArrayList<>();
    private final IdentityHashMap<TextView, ColorStateList> textStates = new IdentityHashMap<>();
    private final IdentityHashMap<ImageView, IconState> iconStates = new IdentityHashMap<>();

    static void install() {
        for (String name : new String[]{"showAtLocation", "showAsDropDown"}) {
            try {
                LiquidGlassModule.hookAfter(PopupWindow.class.getMethod(name, View.class,
                        int.class, int.class, int.class), chain -> {
                    if (!GlassConfig.floatingChat && !GlassConfig.floatingTabs) return;
                    View anchor = (View) chain.getArg(0);
                    PopupWindow popup = (PopupWindow) chain.getThisObject();
                    if (ConversationMenu.capture(popup)) return;
                    View view = popup.getContentView();
                    if (anchor != null && view != null && view.getTag(TAG) == null && view instanceof ViewGroup
                            && anchor.getRootView() != view.getRootView()) {
                        new WeChatMenus(popup, view, anchor.getRootView());
                    }
                });
                HostDiagnostics.menuHooks++;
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
            else HostDiagnostics.record(content, DiagnosticEvent.WX_POPUP);
        } catch (RuntimeException e) {
            restore();
            LiquidGlassModule.logErr("menu layout skipped", e);
        }
        return true;
    }

    private boolean style() {
        View grid = content.findViewById(WeChatLayout.id(content, "kz_"));
        boolean chat = grid instanceof ViewGroup && (grid.findViewById(WeChatLayout.id(content, "jh3")) != null
                || grid.findViewById(WeChatLayout.id(content, "jh2")) != null);
        View row = content.findViewById(WeChatLayout.id(content, chat ? "cg7" : "m7g"));
        if (row == null) return !chat && GlassConfig.floatingTabs && styleConversation();
        if (!(row.getParent() instanceof ViewGroup)) return false;
        if (chat ? !GlassConfig.floatingChat : !GlassConfig.floatingTabs) return false;
        int label = WeChatLayout.id(content, "obc");
        int icon = WeChatLayout.id(content, "h5n");
        if (!chat) return styleHome(row.getId(), label, icon, WeChatLayout.id(content, "d21"));
        ViewGroup card = (ViewGroup) grid;
        if (card.getWidth() <= 0 || card.getHeight() <= 0) return false;
        ArrayList<View> items = new ArrayList<>();
        collect(card, row.getId(), items);
        if (items.isEmpty() || items.size() > 20) return false;
        for (View item : items) {
            if (!(item.findViewById(label) instanceof TextView)
                    || !(item.findViewById(icon) instanceof ImageView)) return false;
        }

        boolean dark = WeChatLayout.night(content);
        float dp = card.getResources().getDisplayMetrics().density;
        // Search suggestions arrive after the initial grid. Their icon and
        // two labels can live outside cg7 and have different resource ids.
        IdentityHashMap<View, Boolean> styled = new IdentityHashMap<>();
        ViewTreeObserver.OnPreDrawListener refresh = () -> {
            tintGrid(card, row.getId(), label, dark, false);
            items.clear();
            collect(card, row.getId(), items);
            for (int i = 0; i < items.size(); i++) {
                View item = items.get(i);
                View title = item.findViewById(label);
                if (!(title instanceof TextView)) continue;
                TextView text = (TextView) title;
                if (!styled.containsKey(item)) {
                    styled.put(item, true);
                    styleItem(item, text, true, dark, dp);
                }
            }
            return true;
        };
        observe(card, refresh);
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

        return surface(card, dark, dp);
    }

    private boolean styleHome(int rowId, int label, int icon, int divider) {
        // Other modules can prepend a row, sometimes even reusing m7g. Find
        // the original group by its four native children, not the first hit.
        ArrayList<View> candidates = new ArrayList<>();
        collect(content, rowId, candidates);
        if (candidates.size() < 4 || candidates.size() > 20) return false;
        ViewGroup list = null;
        View sample = null;
        IdentityHashMap<ViewGroup, Integer> counts = new IdentityHashMap<>();
        for (View item : candidates) {
            if (item == content || !(item.getParent() instanceof ViewGroup parent)
                    || !(item.findViewById(label) instanceof TextView)
                    || !(item.findViewById(icon) instanceof ImageView)) continue;
            if (!parent.getClass().getSimpleName().equals("z3")
                    && !(item.findViewById(divider) instanceof ImageView)) continue;
            if (counts.merge(parent, 1, Integer::sum) == 4) {
                if (list != null) return false;
                list = parent;
                sample = item;
            }
        }
        if (list == null || list.getWidth() <= 0 || sample.getHeight() <= 0) return false;

        ArrayList<HomeRow> rows = new ArrayList<>();
        ViewGroup card = list;
        // Look for rows alongside the original group as well as inside it.
        // Stop at the popup content so we never style the window decor.
        View branch = null;
        for (ViewGroup group = list; ; group = (ViewGroup) group.getParent()) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View item = group.getChildAt(i);
                if (item == branch || item.getVisibility() != View.VISIBLE) continue;
                HomeRow row = new HomeRow(group, i);
                if (item.getId() == rowId && item.findViewById(label) instanceof TextView title
                        && item.findViewById(icon) instanceof ImageView image) {
                    row.nativeRow = true;
                    row.title = title;
                    row.icon = image;
                } else if (item.getWidth() < sample.getWidth() * .7f
                        || item.getHeight() < sample.getHeight() * .5f
                        || item.getHeight() > sample.getHeight() * 1.5f
                        || !row.scan(item, divider) || row.title == null) continue;
                rows.add(row);
                card = group;
            }
            if (group == content) break;
            branch = group;
        }
        if (rows.size() < 4 || rows.size() > 20 || card.getWidth() <= 0 || card.getHeight() <= 0) return false;

        // A nine-patch on an outer wrapper can still show through the corners.
        for (View v = list; ; v = (View) v.getParent()) {
            if (v != card && v.getBackground() != null) background(v, null);
            if (v == content) break;
        }
        if (content.getParent() instanceof View frame && frame.getBackground() != null
                && frame.getBackground() == popup.getBackground()) background(frame, null);
        boolean dark = WeChatLayout.night(content);
        float dp = card.getResources().getDisplayMetrics().density;
        int color = ink(false, dark);
        // A module may insert its shortcut on the next layout. Only rebuild
        // the surface when the menu changes, never on ordinary draw frames.
        ViewGroup nativeList = list;
        int childCount = list.getChildCount();
        int height = content.getHeight();
        observe(card, () -> {
            if (content.getHeight() != height || nativeList.getChildCount() != childCount) {
                restore();
                return new WeChatMenus(popup, content, host).onPreDraw();
            }
            for (HomeRow row : rows) {
                // WeChat can replace the four rows during layout without
                // changing the popup's height or child count.
                View item = row.parent.getChildAt(row.index);
                if (row.nativeRow && item != null && item.getId() == rowId
                        && item.findViewById(label) instanceof TextView title
                        && item.findViewById(icon) instanceof ImageView image) {
                    row.item = item;
                    row.title = title;
                    row.icon = image;
                } else if (row.nativeRow || item != row.item) {
                    restore();
                    return new WeChatMenus(popup, content, host).onPreDraw();
                }
                if (row.styled != item) {
                    styleHomeItem(row, divider, dark, dp, color);
                    row.styled = item;
                }
                applyText(row.title, color);
                if (row.icon != null) applyIcon(row.icon, color);
            }
            return true;
        });
        return surface(card, dark, dp);
    }

    private void styleHomeItem(HomeRow row, int divider, boolean dark, float dp, int color) {
        // Keep the pressed state on the click target inside a wrapped shortcut.
        View target = row.item;
        for (View v = row.title; v != row.item; v = (View) v.getParent()) {
            if (v.getWidth() < row.item.getWidth() * .8f || v.getHeight() < row.item.getHeight() * .8f) continue;
            if (v.isClickable()) target = v;
            if (v.getBackground() != null) background(v, null);
        }
        if (target != row.item && row.item.getBackground() != null) background(row.item, null);
        styleItem(target, row.title, false, dark, dp);
        hide(row.item.findViewById(divider));
        if (row.icon == null) {
            TextView title = row.title;
            ColorStateList old = title.getCompoundDrawableTintList();
            undo.add(() -> title.setCompoundDrawableTintList(old));
            title.setCompoundDrawableTintList(ColorStateList.valueOf(color));
        }
    }

    private static final class HomeRow {
        final ViewGroup parent;
        final int index;
        View item, styled;
        boolean nativeRow;
        TextView title;
        ImageView icon;

        HomeRow(ViewGroup parent, int index) {
            this.parent = parent;
            this.index = index;
            item = parent.getChildAt(index);
        }

        // An injected row has no stable resource IDs or localized label.
        boolean scan(View view, int divider) {
            if (view.getVisibility() != View.VISIBLE || view.getId() == divider) return true;
            if (view instanceof TextView text && text.length() > 0) {
                if (title != null) return false;
                title = text;
            } else if (view instanceof ImageView image && image.getHeight() > item.getHeight() / 10) {
                if (icon != null) return false;
                icon = image;
            } else if (view instanceof ViewGroup group) {
                for (int i = 0; i < group.getChildCount(); i++) {
                    if (!scan(group.getChildAt(i), divider)) return false;
                }
            }
            return true;
        }
    }

    private void observe(View card, ViewTreeObserver.OnPreDrawListener refresh) {
        ViewTreeObserver observer = card.getViewTreeObserver();
        observer.addOnPreDrawListener(refresh);
        undo.add(() -> {
            if (observer.isAlive()) observer.removeOnPreDrawListener(refresh);
        });
        refresh.onPreDraw();
    }

    private boolean styleConversation() {
        ViewGroup wrapper = (ViewGroup) content;
        if (wrapper.getChildCount() != 1 || !(wrapper.getChildAt(0) instanceof ListView)) return false;
        ListView list = (ListView) wrapper.getChildAt(0);
        if (list.getChildCount() < 2 || list.getChildCount() != list.getCount()) return false;
        boolean known = false;
        for (int i = 0; i < list.getChildCount(); i++) {
            if (!(list.getChildAt(i) instanceof TextView)) return false;
            CharSequence label = ((TextView) list.getChildAt(i)).getText();
            known |= "置顶该聊天".contentEquals(label) || "取消置顶".contentEquals(label)
                    || "不显示该聊天".contentEquals(label) || "删除该聊天".contentEquals(label);
        }
        if (!known || list.getWidth() <= 0 || list.getHeight() <= 0) return false;
        boolean dark = WeChatLayout.night(list);
        float dp = list.getResources().getDisplayMetrics().density;
        background(wrapper, null);
        for (int i = 0; i < list.getChildCount(); i++) {
            TextView item = (TextView) list.getChildAt(i);
            applyText(item, ink(delete(item.getText()), dark));
        }
        return surface(list, dark, dp);
    }

    private boolean surface(View card, boolean dark, float dp) {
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

    private static boolean delete(CharSequence text) {
        return "删除".contentEquals(text) || "刪除".contentEquals(text)
                || "Delete".contentEquals(text) || "删除该聊天".contentEquals(text);
    }

    private static int ink(boolean destructive, boolean dark) {
        return destructive ? (dark ? 0xffff9fa5 : 0xffbd1e32)
                : (dark ? 0xfff5f5f7 : 0xff16171b);
    }

    private void tintGrid(View view, int rowId, int labelId, boolean dark, boolean destructive) {
        if (view.getVisibility() != View.VISIBLE) return;
        if (view.getId() == rowId) {
            View title = view.findViewById(labelId);
            destructive = title instanceof TextView && delete(((TextView) title).getText());
        }
        int color = ink(destructive, dark);
        if (view instanceof TextView) {
            if (view.getId() != labelId && !destructive) color = dark ? 0xffccd0db : 0xff444956;
            applyText((TextView) view, color);
        } else if (view instanceof ImageView) {
            if (view.getWidth() > 0 && view.getHeight() > 0) applyIcon((ImageView) view, color);
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                tintGrid(group.getChildAt(i), rowId, labelId, dark, destructive);
            }
        }
    }

    private void styleItem(View item, TextView title, boolean chat, boolean dark, float dp) {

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
        int color = chat && delete(title.getText()) ? 0x20ff4545 : dark ? 0x26ffffff : 0x180e1828;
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

    private void applyText(TextView title, int color) {
        if (!textStates.containsKey(title)) {
            ColorStateList old = title.getTextColors();
            textStates.put(title, old);
            undo.add(() -> title.setTextColor(old));
        }
        if (title.getCurrentTextColor() != color) title.setTextColor(color);
    }

    private void applyIcon(ImageView icon, int color) {
        IconState state = iconStates.get(icon);
        if (state == null) {
            state = new IconState(icon);
            iconStates.put(icon, state);
            undo.add(state::restore);
        }
        state.apply(color);
    }

    // Tint the composited glyph. WeImageView can draw its own path and can
    // replace its drawable after binding. Avoid invalidating it on every frame.
    private static final class IconState {
        private final ImageView view;
        private final int layerType;
        private final ColorFilter oldFilter;
        private final ColorStateList oldTint;
        private final PorterDuff.Mode oldMode;
        private final Paint paint = new Paint();
        private boolean settling;
        private ColorStateList tint;
        private Drawable drawable;
        private int applied;

        IconState(ImageView image) {
            view = image;
            layerType = image.getLayerType();
            oldFilter = image.getColorFilter();
            oldTint = image.getImageTintList();
            oldMode = image.getImageTintMode();
        }

        void apply(int color) {
            boolean changed = applied != color;
            if (changed) {
                applied = color;
                tint = ColorStateList.valueOf(color);
                paint.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
            }
            boolean rebound = changed || drawable != view.getDrawable()
                    || !tint.equals(view.getImageTintList()) || view.getImageTintMode() != PorterDuff.Mode.SRC_IN;
            // WeImageView installs its own white tint during its first draw.
            // Let that pass finish, then correct once without a redraw loop.
            if (rebound || settling) {
                settling = rebound;
                view.setColorFilter(color, PorterDuff.Mode.SRC_IN);
                view.setImageTintList(tint);
                view.setImageTintMode(PorterDuff.Mode.SRC_IN);
                drawable = view.getDrawable();
                view.setLayerType(View.LAYER_TYPE_SOFTWARE, paint);
            }
        }

        void restore() {
            view.setColorFilter(oldFilter);
            view.setImageTintList(oldTint);
            view.setImageTintMode(oldMode);
            view.setLayerType(layerType, null);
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
