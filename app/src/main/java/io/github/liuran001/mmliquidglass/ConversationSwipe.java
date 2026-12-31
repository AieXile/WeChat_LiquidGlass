package io.github.liuran001.mmliquidglass;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import io.github.libxposed.api.XposedInterface;
import java.util.HashSet;
import java.util.Set;

/** Only the home conversation list owns the gesture. Its parent pager also scrolls horizontally. */
final class ConversationSwipe extends Drawable implements View.OnAttachStateChangeListener,
        ViewTreeObserver.OnPreDrawListener, Runnable {
    private static final int TAG = 0x7f5a000b;
    private static final String LIST = "com.tencent.mm.ui.conversation.recycler.ConversationRecyclerView";
    private static final String ITEM = "com.tencent.mm.ui.conversation.ConversationFolderItemView";
    private static final int[] COLORS = {0xff007aff, 0xffff9500, 0xffff3b30};
    private static final Set<Class<?>> HOOKED = new HashSet<>();

    static void attach(ViewGroup list) {
        String type = list.getClass().getName();
        if ((!LIST.equals(type) && !"com.tencent.mm.ui.conversation.ConversationListView".equals(type))
                || list.getTag(TAG) != null) return;
        if (!HOOKED.contains(list.getClass())) {
            try {
                LiquidGlassModule.hookConversationTouch(list.getClass().getDeclaredMethod(
                        "dispatchTouchEvent", MotionEvent.class));
                HOOKED.add(list.getClass());
            } catch (ReflectiveOperationException | RuntimeException e) {
                LiquidGlassModule.logErr("conversation swipe unavailable", e);
                return;
            }
        }
        list.setTag(TAG, new ConversationSwipe(list));
        HostDiagnostics.record(list, DiagnosticEvent.WX_SWIPE, list.getClass().getSimpleName());
    }

    private final ViewGroup list;
    private final int slop, countId, dotId;
    private final float dp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect visible = new Rect();
    private final Spring spring = new Spring(.82f, 440, .4f, 0);
    private View candidate, row;
    private VelocityTracker velocity;
    private float downX, downY, start, width, offset;
    private boolean dragging, dismissTap, wasOpen, captured;
    private int pressed = -1, rowTop;
    private long frame;
    private String mark;

    private ConversationSwipe(ViewGroup list) {
        this.list = list;
        dp = list.getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(list.getContext()).getScaledTouchSlop();
        countId = WeChatLayout.id(list, "o_u");
        dotId = WeChatLayout.id(list, "a_h");
        paint.setTextAlign(Paint.Align.CENTER);
        list.addOnAttachStateChangeListener(this);
    }

    static Object dispatch(XposedInterface.Chain chain) throws Throwable {
        ViewGroup list = (ViewGroup) chain.getThisObject();
        ConversationSwipe swipe = (ConversationSwipe) list.getTag(TAG);
        if (swipe == null) return chain.proceed();
        MotionEvent event = (MotionEvent) chain.getArg(0);
        boolean owned = swipe.captured && event.getActionMasked() != MotionEvent.ACTION_DOWN;
        boolean take = swipe.touch(event);
        if (!owned && !take) {
            Object result = chain.proceed();
            // Let the recycler see DOWN, but keep the pager from stealing the first MOVE.
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN && swipe.candidate != null
                    && list.getParent() != null) {
                list.getParent().requestDisallowInterceptTouchEvent(true);
            }
            return result;
        }
        if (!owned) {
            // Cancel the original press exactly once, including the pending long click.
            MotionEvent cancel = MotionEvent.obtain(event);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            try {
                chain.proceed(new Object[]{cancel});
            } finally {
                cancel.recycle();
            }
            if (swipe.dragging && list.getParent() != null) list.getParent().requestDisallowInterceptTouchEvent(true);
        }
        return true;
    }

    private View itemAt(float y) {
        for (int i = list.getChildCount() - 1; i >= 0; i--) {
            View child = list.getChildAt(i);
            if (y >= child.getTop() && y < child.getBottom() && child.isShown()
                    && child.isLongClickable() && child.isEnabled() && child.getTranslationY() == 0
                    && (child == row || child.getTranslationX() == 0)
                    && ITEM.equals(child.getClass().getName())) return child;
        }
        return null;
    }

    private boolean touch(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            finishTouch();
            if (!GlassConfig.floatingTabs || !list.hasWindowFocus()) {
                clearRow();
                return false;
            }
            downX = e.getX();
            downY = e.getY();
            candidate = itemAt(downY);
            dismissTap = row != null;
            if (row != null && row != candidate) settle(false);
            wasOpen = row != null && row == candidate && spring.target() > 0;
            if (wasOpen && Math.abs(offset - width) < width * .06f) {
                // Accept taps as soon as the labels are in place, including the spring's tail.
                list.removeCallbacks(this);
                spring.snapTo(width);
                move(width);
                pressed = SwipeGeometry.action(row.getRight() - downX, width);
            }
            if (candidate != null) {
                velocity = VelocityTracker.obtain();
                velocity.addMovement(e);
                invalidateSelf();
            }
            return false;
        }
        if (action == MotionEvent.ACTION_CANCEL || e.getPointerCount() != 1 || !GlassConfig.floatingTabs) {
            boolean swallow = captured && action != MotionEvent.ACTION_CANCEL;
            finishTouch();
            captured = swallow;
            settle(false);
            return false;
        }
        if (candidate == null && !dismissTap) {
            if (action == MotionEvent.ACTION_UP) finishTouch();
            return false;
        }
        if (velocity != null) velocity.addMovement(e);
        float dx = e.getX() - downX, dy = e.getY() - downY;
        if (action == MotionEvent.ACTION_MOVE && !dragging) {
            if (Math.max(Math.abs(dx), Math.abs(dy)) <= slop) return false;
            if (candidate == null || candidate != itemAt(downY) || (!wasOpen && dx >= 0)
                    || !SwipeGeometry.horizontal(dx, dy, slop)
                    || e.getEventTime() - e.getDownTime() >= ViewConfiguration.getLongPressTimeout()) {
                finishTouch();
                settle(false);
                return false;
            }
            if (row != candidate) {
                clearRow();
                show(candidate);
            }
            start = offset + Math.copySign(slop, dx);
            captured = dragging = true;
            HostDiagnostics.record(list, DiagnosticEvent.WX_SWIPE_HIT);
            pressed = -1;
            list.removeCallbacks(this);
        }
        if (dragging && action == MotionEvent.ACTION_MOVE) {
            move(SwipeGeometry.reveal(start - dx, width));
            return true;
        }
        if (action != MotionEvent.ACTION_UP) return false;
        boolean take = dragging || dismissTap;
        if (dragging) {
            velocity.computeCurrentVelocity(1000);
            settle(SwipeGeometry.open(offset, width, velocity.getXVelocity() / dp, wasOpen));
        } else if (dismissTap) {
            boolean tap = pressed >= 0 && row != null && candidate == row && itemAt(e.getY()) == row
                    && Math.max(Math.abs(dx), Math.abs(dy)) <= slop
                    && e.getEventTime() - e.getDownTime() < ViewConfiguration.getLongPressTimeout()
                    && pressed == SwipeGeometry.action(row.getRight() - e.getX(), width);
            if (tap) {
                View target = row;
                int index = pressed;
                String label = mark;
                clearRow();
                ConversationMenu.select(target, index, label);
            } else settle(false);
        }
        finishTouch();
        return take;
    }

    private void finishTouch() {
        if (velocity != null) {
            velocity.recycle();
            velocity = null;
            if (list.getParent() != null) list.getParent().requestDisallowInterceptTouchEvent(false);
        }
        candidate = null;
        pressed = -1;
        captured = dragging = dismissTap = false;
        invalidateSelf();
    }

    private void show(View item) {
        row = item;
        rowTop = row.getTop();
        width = Math.min(224 * dp, row.getWidth() * .76f);
        View count = row.findViewById(countId), dot = row.findViewById(dotId);
        mark = (count != null && count.isShown()) || (dot != null && dot.isShown()) ? "标为已读" : "标为未读";
        setBounds(0, rowTop, list.getWidth(), row.getBottom());
        row.addOnAttachStateChangeListener(this);
        list.getViewTreeObserver().addOnPreDrawListener(this);
        list.getOverlay().add(this);
    }

    private void clearRow() {
        if (row == null) return;
        list.removeCallbacks(this);
        if (list.getViewTreeObserver().isAlive()) list.getViewTreeObserver().removeOnPreDrawListener(this);
        list.getOverlay().remove(this);
        row.removeOnAttachStateChangeListener(this);
        if (row.getTranslationX() == -offset) row.setTranslationX(0);
        row = null;
        offset = 0;
        spring.snapTo(0);
    }

    private void move(float distance) {
        offset = Math.max(0, distance);
        row.setTranslationX(-offset);
        invalidateSelf();
    }

    private void settle(boolean open) {
        if (row == null) return;
        list.removeCallbacks(this);
        spring.snapTo(offset);
        spring.animateTo(open ? width : 0);
        frame = System.nanoTime();
        list.postOnAnimation(this);
    }

    @Override public void run() {
        if (row == null) return;
        long now = System.nanoTime();
        boolean running = spring.update((now - frame) * 1e-9f);
        frame = now;
        move(spring.value());
        if (running) list.postOnAnimation(this);
        else if (offset == 0) clearRow();
    }

    @Override public boolean onPreDraw() {
        if (row != null && (!GlassConfig.floatingTabs || !row.isShown() || !list.hasWindowFocus()
                || row.getTop() != rowTop || row.getBottom() != getBounds().bottom
                || row.getTranslationY() != 0 || row.getTranslationX() != -offset
                || list.getWidth() != getBounds().right || !row.getGlobalVisibleRect(visible))) {
            reset();
        }
        return true;
    }

    private void reset() {
        boolean swallow = captured;
        finishTouch();
        captured = swallow;
        clearRow();
    }

    @Override public void onViewDetachedFromWindow(View v) { reset(); }
    @Override public void onViewAttachedToWindow(View v) {}

    @Override public void draw(Canvas canvas) {
        if (row == null || offset <= 0) return;
        float left = row.getRight() - offset, top = rowTop, bottom = row.getBottom();
        paint.setTextSize(Math.min(16 * dp, width * .079f));
        float y = (top + bottom - paint.ascent() - paint.descent()) / 2;
        for (int i = 0; i < 3; i++) {
            float right = row.getRight() - offset * (i == 0 ? .60f : i == 1 ? .28f : 0);
            int save = canvas.save();
            canvas.clipRect(Math.round(left), top, Math.round(right), bottom);
            canvas.drawColor(COLORS[i]);
            if (pressed == i) canvas.drawColor(0x26000000);
            paint.setColor(0xffffffff);
            paint.setAlpha(Math.min(255, (int) (offset / width * 340)));
            canvas.drawText(i == 0 ? mark : i == 1 ? "不显示" : "删除", (left + right) / 2, y, paint);
            canvas.restoreToCount(save);
            left = right;
        }
    }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
}
