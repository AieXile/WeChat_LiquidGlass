package io.github.liuran001.mmliquidglass;

import android.view.View;
import android.view.ViewGroup.MarginLayoutParams;

// The standard AIO constrains the editor between the row and the send button.
// Keep its padding intact: QQ measures and hit-tests the reply in editor space.
final class QQInputSpacing {
    private final View editor, button;
    private final float dp;
    private MarginLayoutParams field, send;
    private int left, right, width, appliedLeft, appliedRight, appliedWidth;
    private float layoutColumn, shift;

    QQInputSpacing(View editor, View button, float dp) {
        this.editor = editor;
        this.button = button;
        this.dp = dp;
    }

    void update(float column, float target, boolean moving, boolean styled, boolean wideReply) {
        if (!styled || !button.isShown() || editor.getParent() != button.getParent()
                || editor.getLayoutDirection() != View.LAYOUT_DIRECTION_LTR
                || !(editor.getLayoutParams() instanceof MarginLayoutParams)
                || !(button.getLayoutParams() instanceof MarginLayoutParams)) {
            restore();
            return;
        }
        MarginLayoutParams f = (MarginLayoutParams) editor.getLayoutParams();
        MarginLayoutParams b = (MarginLayoutParams) button.getLayoutParams();
        if (field != f || send != b) {
            restore();
            // Only the physical left/right constraints of QQ's 8v layout.
            if (f.width != 0 || b.width <= 0 || f.isMarginRelative() || b.isMarginRelative()
                    || editor.getWidth() <= 0 || button.getWidth() <= 0
                    || editor.getLeft() != f.leftMargin
                    || Math.abs(button.getLeft() - editor.getRight() - f.rightMargin) > dp) return;
            field = f;
            send = b;
            left = appliedLeft = f.leftMargin;
            right = appliedRight = f.rightMargin;
            width = appliedWidth = b.width;
        }
        if (f.leftMargin != appliedLeft) left = f.leftMargin;
        if (f.rightMargin != appliedRight) right = f.rightMargin;
        if (b.width != appliedWidth) width = b.width;
        // Keep the narrower text layout throughout a transition. Translate
        // the native view (including the close target) without asking QQ to
        // rebuild the reply bitmap or rewrap the draft on every frame.
        layoutColumn = moving ? Math.max(layoutColumn, target) : target;
        int start = Math.max(left, Math.round(layoutColumn) - editor.getPaddingLeft());
        int hit = wideReply ? Math.round(QQChatLayout.sendHitWidth(width, dp)) : width;
        // QQ regenerates both the preview and its close target on width change.
        // Keep the right edge of the bitmap clear of the translated hit area.
        int end = wideReply ? Math.max(0, Math.round(layoutColumn + 2 * dp - hit * .5f)
                - b.rightMargin - editor.getPaddingRight()) : right;
        apply(start, end, hit);
        if (editor.getTranslationX() == shift && (moving || shift != 0)) {
            int visualLeft = Math.max(left, Math.round(column) - editor.getPaddingLeft());
            float next = moving || editor.getLeft() != start ? visualLeft - editor.getLeft() : 0;
            if (next != shift) editor.setTranslationX(shift = next);
        }
    }

    private void apply(int start, int end, int hit) {
        appliedLeft = start;
        appliedRight = end;
        appliedWidth = hit;
        if (button.getLayoutParams() == send && send.width != hit) {
            send.width = hit;
            button.requestLayout();
        }
        if (editor.getLayoutParams() == field && (field.leftMargin != start || field.rightMargin != end)) {
            field.leftMargin = start;
            field.rightMargin = end;
            editor.requestLayout();
        }
    }

    void restore() {
        if (field == null) return;
        if (shift != 0 && editor.getTranslationX() == shift) editor.setTranslationX(0);
        layoutColumn = shift = 0;
        apply(field.leftMargin == appliedLeft ? left : field.leftMargin,
                field.rightMargin == appliedRight ? right : field.rightMargin,
                send.width == appliedWidth ? width : send.width);
        field = send = null;
    }
}
