package io.github.liuran001.mmliquidglass;

import android.graphics.Outline;
import android.view.View;
import android.view.ViewOutlineProvider;

// Leave the QQ text, enabled/pressed colors, accessibility and click handler intact.
final class QQSendButton extends ViewOutlineProvider implements View.OnLayoutChangeListener {
    private final View button, row;
    private final ViewOutlineProvider original;
    private final boolean clipped;
    private final float base;
    private float applied;

    QQSendButton(View button, View row) {
        this.button = button;
        this.row = row;
        original = button.getOutlineProvider();
        clipped = button.getClipToOutline();
        base = applied = button.getTranslationX();
        button.setOutlineProvider(this);
        button.setClipToOutline(true);
        button.addOnLayoutChangeListener(this);
        row.addOnLayoutChangeListener(this);
        align();
    }

    @Override public void getOutline(View view, Outline outline) {
        int w = view.getWidth(), h = view.getHeight(), d = Math.min(w, h);
        int x = (w - d) / 2, y = (h - d) / 2;
        outline.setOval(x, y, x + d, y + d);
    }

    @Override public void onLayoutChange(View v, int l, int t, int r, int b,
                                         int oldL, int oldT, int oldR, int oldB) {
        align();
    }

    private void align() {
        // Compact mode already positions the button in a separate frame.
        if (button.getParent() != row || button.getTranslationX() != applied
                || button.getWidth() == 0 || row.getHeight() == 0) return;
        float center = QQChatLayout.sendCenter(row.getWidth(), row.getHeight(),
                row.getResources().getDisplayMetrics().density, row.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
        // The invisible portion of the wide native button can extend past
        // the row. Align the actual circle, including odd-pixel diameters.
        int d = Math.min(button.getWidth(), button.getHeight());
        applied = center - button.getLeft() - (button.getWidth() - d) / 2 - d * .5f;
        button.setTranslationX(applied);
    }

    void restore() {
        button.removeOnLayoutChangeListener(this);
        row.removeOnLayoutChangeListener(this);
        if (button.getTranslationX() == applied) button.setTranslationX(base);
        if (button.getOutlineProvider() == this) {
            button.setOutlineProvider(original);
            button.setClipToOutline(clipped);
        }
    }
}
