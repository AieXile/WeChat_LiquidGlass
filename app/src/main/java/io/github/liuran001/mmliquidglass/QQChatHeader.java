package io.github.liuran001.mmliquidglass;

import android.graphics.RectF;
import android.view.View;
import android.os.Build;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.ArrayList;

// QQ adds the status row, decorations and call buttons after inflating the title.
// Keep each native child in its original parent, including its touch delegate.
final class QQChatHeader {
    private static final String NAME = "com.tencent.mobileqq.aio.widget.CommonTextView";
    private static final String STATUS = "com.tencent.mobileqq.aio.widget.NTViewFlipper";
    private static final String MEDAL = "com.tencent.mobileqq.aio.widget.CommonImageView";
    private final ViewGroup bar;
    private final float dp;
    private final ArrayList<Shift> shifts = new ArrayList<>();
    private final ArrayList<Shift> icons = new ArrayList<>(3);
    private final ArrayList<View> members = new ArrayList<>(3);
    private final RectF hit = new RectF();
    private final GlassButtonInteraction.MultiTouchDelegate delegate;
    private int oldHeight, appliedHeight;
    private TextView limited;
    private int nativeMax, appliedMax;
    final RectF back = new RectF(), actions = new RectF();
    final ChatTitleCapsule capsule = new ChatTitleCapsule();
    private final RectF next = new RectF();

    QQChatHeader(ViewGroup bar, float dp) {
        this.bar = bar;
        this.dp = dp;
        if (Build.VERSION.SDK_INT >= 29) {
            delegate = new GlassButtonInteraction.MultiTouchDelegate(bar, bar.getTouchDelegate());
            bar.setTouchDelegate(delegate);
        } else delegate = null;
        ViewGroup.LayoutParams params = bar.getLayoutParams();
        int desired = Math.round(ChatHeaderGeometry.ROW_DP * dp);
        if (params != null && params.height > 0 && params.height < desired) {
            oldHeight = params.height;
            params.height = appliedHeight = desired;
            bar.requestLayout();
        }
    }

    boolean update(View arrow, View menu, boolean moving) {
        float radius = Math.min(ChatHeaderGeometry.BUTTON_DP * dp * .5f, bar.getHeight() * .5f - 2 * dp);
        if (!moving) for (Shift icon : icons) icon.used = false;
        boolean changed = group(arrow, back, true, radius, moving);
        changed |= group(menu, actions, false, radius, moving);
        if (!moving) {
            for (int i = icons.size() - 1; i >= 0; i--) {
                Shift icon = icons.get(i);
                if (icon.used) continue;
                if (delegate != null) delegate.clearTarget(icon.view);
                icons.remove(i).restore();
            }
        }
        centerTitle();
        changed |= capsule.finish(back, actions, bar.getHeight(), dp);
        float dy = capsule.contentShiftY();
        for (Shift shift : shifts) shift.applyY(dy);
        return changed;
    }

    private static boolean visible(View v) {
        return v != null && v.getVisibility() == View.VISIBLE && v.getAlpha() > 0
                && v.getWidth() > 0 && v.getHeight() > 0;
    }

    private boolean group(View anchor, RectF bounds, boolean isBack, float radius, boolean moving) {
        next.setEmpty();
        if (visible(anchor) && radius > 0) {
            members.clear();
            members.add(anchor);
            float left = anchor.getLeft(), right = left + anchor.getWidth();
            float first = (left + right) / 2, last = first;
            for (int i = 0; i < bar.getChildCount(); i++) {
                View child = bar.getChildAt(i);
                if (child == anchor || !visible(child)) continue;
                String type = child.getClass().getName();
                if (isBack) {
                    if (!QQChatLayout.BADGE.equals(type)) continue;
                } else if (!QQChatLayout.MENU.equals(type)
                        && !(child instanceof ImageView && child.isClickable() && !MEDAL.equals(type)
                        && child.getLeft() >= bar.getWidth() * .65f)) continue;
                float x = child.getLeft(), end = x + child.getWidth();
                float cx = (x + end) / 2;
                if (Math.abs(cx - (anchor.getLeft() + anchor.getWidth() / 2f)) > bar.getWidth() * .35f) continue;
                members.add(child);
                first = Math.min(first, cx);
                last = Math.max(last, cx);
                left = Math.min(left, x);
                right = Math.max(right, end);
            }
            float y = bar.getHeight() * .5f;
            float start = ChatHeaderGeometry.capStart(first, left, radius, dp);
            float end = ChatHeaderGeometry.capEnd(last, right, radius, dp);
            float inset = ChatHeaderGeometry.SIDE_DP * dp;
            float dx = middle(anchor) < bar.getWidth() * .5f ? inset - start : bar.getWidth() - inset - end;
            next.set(start + dx, y - radius, end + dx, y + radius);
            if (!moving) placeButtons(dx);
        }
        boolean changed = !bounds.equals(next);
        bounds.set(next);
        return changed;
    }

    // Preserve QQ's native icon sizes. Divide each capsule at the midpoints
    // between the existing buttons so the extra glass is also tappable.
    private void placeButtons(float dx) {
        for (View child : members) {
            shiftFor(icons, child).apply(dx);
            if (delegate == null || !child.isClickable()) continue;
            hit.set(next);
            for (View other : members) {
                if (child == other || !other.isClickable()) continue;
                float split = (middle(child) + middle(other)) * .5f + dx;
                if (middle(other) < middle(child)) hit.left = Math.max(hit.left, split);
                else hit.right = Math.min(hit.right, split);
            }
            delegate.setTarget(child, hit, 0);
        }
    }

    private void centerTitle() {
        capsule.begin();
        for (Shift shift : shifts) shift.used = false;
        View name = null, status = null;
        float left = Float.MAX_VALUE, right = 0;
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            if (!visible(child)) continue;
            String type = child.getClass().getName();
            if (STATUS.equals(type)) status = child;
            if (NAME.equals(type) && name == null) name = child;
            if (!decoration(type)) continue;
            left = Math.min(left, child.getLeft());
            right = Math.max(right, child.getRight());
        }
        if (name != null && !back.isEmpty() && !actions.isEmpty()) {
            boolean wrap = GlassConfig.titleCapsule && name instanceof TextView text && text.length() > 0;
            float inset = (wrap ? 18 : 4) * dp;
            float safeLeft = Math.min(back.right, actions.right) + inset;
            float safeRight = Math.max(back.left, actions.left) - inset;
            limitName(name, ChatHeaderGeometry.nameWidth(bar.getWidth(), safeLeft, safeRight,
                    right - left - name.getWidth()));
            float delta = ChatHeaderGeometry.titleShift(bar.getWidth(), left, right, safeLeft, safeRight);
            for (int i = 0; i < bar.getChildCount(); i++) {
                View v = bar.getChildAt(i);
                if (visible(v) && decoration(v.getClass().getName())) {
                    shiftFor(shifts, v).apply(delta);
                }
            }
            if (status != null) {
                shiftFor(shifts, status).fitStatus(wrap, bar.getWidth(), safeLeft, safeRight);
            }
            // Measure the native positions before our last vertical correction.
            // A single translation preserves the gap between name and status.
            if (wrap) for (Shift shift : shifts) {
                if (!shift.used) continue;
                float y = shift.view.getTop() + shift.baseY;
                if (shift.view == status) capsule.includeStatusAt(status, y);
                else capsule.includeAt(shift.view, shift.view.getX(), y);
            }
        } else restoreWidth();
        for (int i = shifts.size() - 1; i >= 0; i--) {
            if (!shifts.get(i).used) shifts.remove(i).restore();
        }
    }

    private void limitName(View name, int width) {
        if (limited != null && (name != limited || limited.getMaxWidth() != appliedMax)) restoreWidth();
        if (!(name instanceof TextView) || width < 12 * dp) {
            restoreWidth();
            return;
        }
        TextView text = (TextView) name;
        if (limited == null) {
            if (text.getWidth() <= width || text.getMaxWidth() < 0) return;
            limited = text;
            nativeMax = text.getMaxWidth();
        }
        appliedMax = Math.min(nativeMax, width);
        if (text.getMaxWidth() != appliedMax) text.setMaxWidth(appliedMax);
    }

    private void restoreWidth() {
        if (limited != null && limited.getMaxWidth() == appliedMax) limited.setMaxWidth(nativeMax);
        limited = null;
    }

    private static float middle(View view) { return (view.getLeft() + view.getRight()) * .5f; }

    private static boolean decoration(String type) {
        return NAME.equals(type) || MEDAL.equals(type);
    }

    private static Shift shiftFor(ArrayList<Shift> shifts, View v) {
        for (Shift shift : shifts) {
            if (shift.view == v) return shift;
        }
        Shift entry = new Shift(v);
        shifts.add(entry);
        return entry;
    }

    void restore() {
        restoreWidth();
        if (Build.VERSION.SDK_INT >= 29 && delegate != null && bar.getTouchDelegate() == delegate) {
            bar.setTouchDelegate(delegate.getFallback());
        }
        ViewGroup.LayoutParams params = bar.getLayoutParams();
        if (appliedHeight > 0 && params != null && params.height == appliedHeight) {
            params.height = oldHeight;
            bar.requestLayout();
        }
        for (Shift icon : icons) icon.restore();
        icons.clear();
        for (Shift shift : shifts) shift.restore();
        shifts.clear();
    }

    private static final class Shift {
        final View view;
        float base, applied, baseY, appliedY;
        float nativeScaleX, nativeScaleY, appliedScaleX, appliedScaleY;
        boolean scaled;
        boolean used;
        Shift(View view) {
            this.view = view;
            base = applied = view.getTranslationX();
            baseY = appliedY = view.getTranslationY();
        }
        void apply(float dx) {
            used = true;
            if (view.getTranslationX() != applied) base = view.getTranslationX();
            if (view.getTranslationY() != appliedY) baseY = appliedY = view.getTranslationY();
            applied = dx;
            if (view.getTranslationX() != applied) view.setTranslationX(applied);
        }
        void fitStatus(boolean wrap, float width, float safeLeft, float safeRight) {
            if (!scaled || view.getScaleX() != appliedScaleX) nativeScaleX = view.getScaleX();
            if (!scaled || view.getScaleY() != appliedScaleY) nativeScaleY = view.getScaleY();
            float factor = wrap ? ChatHeaderGeometry.statusScale(width, safeLeft, safeRight,
                    view.getWidth() * nativeScaleX) : 1f;
            scaled = factor < 1f;
            appliedScaleX = nativeScaleX * factor;
            appliedScaleY = nativeScaleY * factor;
            if (view.getScaleX() != appliedScaleX) view.setScaleX(appliedScaleX);
            if (view.getScaleY() != appliedScaleY) view.setScaleY(appliedScaleY);
            float left = view.getLeft() + (wrap ? (1 - appliedScaleX) * view.getPivotX() : 0);
            float right = wrap ? left + appliedScaleX * view.getWidth() : view.getRight();
            apply(ChatHeaderGeometry.titleShift(width, left, right, safeLeft, safeRight));
        }
        void applyY(float dy) {
            appliedY = baseY + dy;
            if (view.getTranslationY() != appliedY) view.setTranslationY(appliedY);
        }
        void restore() {
            if (scaled && view.getScaleX() == appliedScaleX) view.setScaleX(nativeScaleX);
            if (scaled && view.getScaleY() == appliedScaleY) view.setScaleY(nativeScaleY);
            if (view.getTranslationX() == applied) view.setTranslationX(base);
            if (appliedY != baseY && view.getTranslationY() == appliedY) view.setTranslationY(baseY);
        }
    }
}
