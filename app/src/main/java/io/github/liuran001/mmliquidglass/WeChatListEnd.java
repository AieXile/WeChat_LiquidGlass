package io.github.liuran001.mmliquidglass;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;

// Draw only beyond the last visible child. Keep the host background, overscroll,
// selection, scroll padding and list item drawing intact.
final class WeChatListEnd extends Drawable implements View.OnLayoutChangeListener, View.OnAttachStateChangeListener,
        android.view.ViewTreeObserver.OnScrollChangedListener {
    private static final int TAG = 0x7f5a0006;
    private final ViewGroup list;
    private final android.graphics.Paint paint = new android.graphics.Paint();

    private WeChatListEnd(ViewGroup list) { this.list = list; }

    static void attach(ViewGroup list) {
        if (list.getTag(TAG) != null || !list.isAttachedToWindow()) return;
        String name = list.getClass().getName();
        if (!name.endsWith(".ConversationRecyclerView") && !(name.endsWith(".WxRecyclerView")
                && hasContactHeader(list, 3))) return;
        WeChatListEnd end = new WeChatListEnd(list);
        list.setTag(TAG, end);
        list.addOnLayoutChangeListener(end);
        list.addOnAttachStateChangeListener(end);
        list.getViewTreeObserver().addOnScrollChangedListener(end);
        end.setBounds(0, 0, list.getWidth(), list.getHeight());
        list.getOverlay().add(end);
    }

    private static boolean hasContactHeader(ViewGroup parent, int depth) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child.getClass().getName().startsWith("com.tencent.mm.ui.contact.")) return true;
            if (depth > 0 && child instanceof ViewGroup && hasContactHeader((ViewGroup) child, depth - 1)) return true;
        }
        return false;
    }

    @Override public void draw(Canvas canvas) {
        if (!GlassConfig.floatingTabs || list.getChildCount() == 0) return;
        int bottom = list.getHeight() - list.getPaddingBottom();
        int color = (list.getResources().getConfiguration().uiMode & 48) == 32 ? 0xff191919 : 0xffffffff;
        for (int i = 0; i < list.getChildCount(); i++) {
            View child = list.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) continue;
            bottom = Math.max(bottom, child.getBottom() + Math.round(child.getTranslationY()));
            Drawable bg = child.getBackground();
            if (bg != null && bg.getCurrent() instanceof ColorDrawable) {
                int sample = ((ColorDrawable) bg.getCurrent()).getColor();
                if ((sample >>> 24) == 255 && !child.isPressed()) color = sample;
            }
        }
        if (bottom >= list.getHeight()) return;
        paint.setColor(color);
        canvas.drawRect(0, bottom, list.getWidth(), list.getHeight(), paint);
    }

    @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
        setBounds(0, 0, r-l, b-t);
    }
    @Override public void onScrollChanged() { invalidateSelf(); }
    @Override public void onViewAttachedToWindow(View v) {}
    @Override public void onViewDetachedFromWindow(View v) {
        list.getOverlay().remove(this);
        if (list.getViewTreeObserver().isAlive()) list.getViewTreeObserver().removeOnScrollChangedListener(this);
        list.removeOnLayoutChangeListener(this);
        list.removeOnAttachStateChangeListener(this);
        list.setTag(TAG, null);
    }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
}
