package io.github.liuran001.mmliquidglass;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.ListView;

// The native adapter owns rows, separators, badges and recycling. Only mask the
// outside corners of a contiguous group, never the dividers within the group.
final class WeChatCards extends Drawable implements View.OnAttachStateChangeListener,
        View.OnLayoutChangeListener, ViewTreeObserver.OnScrollChangedListener {
    private static final int TAG = 0x7f5a0008;
    private final ListView list;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mask = new Path();
    private final int left, top, right, inset, extraTop, rowId, avatarId;
    private final float radius;

    static void attach(ViewGroup view) {
        if (!(view instanceof ListView) || view.getId() != android.R.id.list || view.getTag(TAG) != null
                || !view.isAttachedToWindow() || !view.getClass().getName().equals(
                "com.tencent.mm.ui.widget.listview.PullDownListView")) return;
        if (!(view.getParent() instanceof View) || !view.getParent().getClass().getName()
                .equals("com.tencent.mm.view.TouchableLayout")) return;
        View parent = (View) view.getParent();
        boolean profile = parent.getParent() instanceof View && parent.getParent().getClass()
                .getName().equals("com.tencent.mm.ui.ProfileDispatchTouchEventLayout");
        int row = WeChatLayout.id(view, "m7k");
        if (row == 0 || view.findViewById(row) == null || view.getWidth() == 0) return;
        new WeChatCards((ListView) view, profile, row);
        HostDiagnostics.record(view, profile ? DiagnosticEvent.WX_PROFILE : DiagnosticEvent.WX_DISCOVER);
    }

    private WeChatCards(ListView list, boolean profile, int row) {
        this.list = list;
        rowId = row;
        avatarId = profile ? WeChatLayout.id(list, "jlx") : 0;
        float dp = list.getResources().getDisplayMetrics().density;
        radius = 14 * dp;
        inset = Math.min(Math.round(16 * dp), list.getWidth() / 20);
        extraTop = profile ? 0 : Math.round(8 * dp);
        left = list.getPaddingLeft();
        right = list.getPaddingRight();
        top = list.getPaddingTop();
        list.setTag(TAG, this);
        list.setPadding(left + inset, top + extraTop, right + inset, list.getPaddingBottom());
        list.addOnAttachStateChangeListener(this);
        list.addOnLayoutChangeListener(this);
        list.getViewTreeObserver().addOnScrollChangedListener(this);
        setBounds(0, 0, list.getWidth(), list.getHeight());
        list.getOverlay().add(this);
    }

    @Override public void draw(Canvas c) {
        if (!GlassConfig.floatingTabs) return;
        paint.setColor(WeChatLayout.night(list) ? 0xff111111 : 0xffededed);
        int count = list.getChildCount();
        for (int i = 0; i < count; i++) {
            View v = list.getChildAt(i);
            if (v.getVisibility() != View.VISIBLE || v.getHeight() < radius * 2) continue;
            float y = v.getY(), bottom = y + v.getHeight();
            if (v.getId() == rowId) {
                while (i + 1 < count && list.getChildAt(i + 1).getId() == rowId) {
                    v = list.getChildAt(++i);
                    bottom = v.getY() + v.getHeight();
                }
                round(c, v, y + 1, bottom);
            } else if (avatarId != 0 && list.getFirstVisiblePosition() + i == 0) {
                View identity = v.findViewById(avatarId);
                if (identity == null) continue;
                int offset = 0;
                for (View child = identity; child != v && child.getParent() instanceof View;
                        child = (View) child.getParent()) offset += child.getTop();
                float start = y + Math.max(0, offset - radius * 1.65f);
                if (bottom - start < radius * 2) continue;
                c.drawRect(0, y, list.getWidth(), start, paint);
                round(c, v, start, bottom);
            }
        }
    }

    private void round(Canvas c, View v, float y, float bottom) {
        mask.rewind();
        mask.setFillType(Path.FillType.EVEN_ODD);
        mask.addRect(0, y - 1, list.getWidth(), bottom, Path.Direction.CW);
        // Keep WeChat's 1 px bottom separator under the mask, including the avatar card.
        mask.addRoundRect(v.getLeft(), y, v.getRight(), bottom - 1, radius, radius, Path.Direction.CW);
        c.drawPath(mask, paint);
    }

    @Override public void onScrollChanged() { invalidateSelf(); }
    @Override public void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob) {
        setBounds(0, 0, r-l, b-t);
        invalidateSelf();
    }
    @Override public void onViewAttachedToWindow(View v) {}
    @Override public void onViewDetachedFromWindow(View v) {
        list.getOverlay().remove(this);
        if (list.getViewTreeObserver().isAlive()) list.getViewTreeObserver().removeOnScrollChangedListener(this);
        list.removeOnAttachStateChangeListener(this);
        list.removeOnLayoutChangeListener(this);
        list.setTag(TAG, null);
        list.setPadding(left, top, right, list.getPaddingBottom());
    }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
}
