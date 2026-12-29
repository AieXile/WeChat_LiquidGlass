package io.github.liuran001.mmliquidglass;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.text.style.DynamicDrawableSpan;
import android.widget.EditText;

// QQ installs the reply preview as the editor's top compound drawable. Its
// movement method and accessibility delegate both use the original span's size.
final class QQReply {
    private final EditText editor;
    private final int tagId;
    private boolean unavailable;
    private Chip chip;
    private Object owner;

    QQReply(EditText editor) {
        this.editor = editor;
        tagId = QQChat.id(editor, "gja");
    }

    void update(int accent) {
        if (tagId == 0 || unavailable) return;
        try {
            sync(accent);
        } catch (RuntimeException | LinkageError error) {
            unavailable = true;
            restore();
            LiquidGlassModule.logErr("QQ reply styling unavailable", error);
        }
    }

    boolean active() {
        return chip != null;
    }

    private void sync(int accent) {
        Object tag = editor.getTag(tagId);
        if (chip != null && tag == owner) {
            chip.tint(accent);
            if (chip.getCallback() != editor) {
                // QQ temporarily swaps in the pressed close icon. Keep the
                // same editor width until QQ clears or replaces the span.
                Drawable[] current = editor.getCompoundDrawables();
                if (current[1] == chip.original && current[0] == null && current[2] == null && current[3] == null) {
                    editor.setCompoundDrawables(null, chip, null, null);
                }
            }
            return;
        }
        if (chip != null) restore();
        if (!(tag instanceof DynamicDrawableSpan)
                || !tag.getClass().getName().startsWith("com.tencent.mobileqq.aio.reply.")) return;
        Drawable[] icons = editor.getCompoundDrawables();
        Drawable top = icons[1];
        if (!(top instanceof BitmapDrawable) || top.getBounds().isEmpty()
                || top != ((DynamicDrawableSpan) tag).getDrawable()) return;
        // Only the standalone reply layout is known. Never reset a side icon,
        // a pressed replacement, or a drawable owned by another input mode.
        if (icons[0] != null || icons[2] != null || icons[3] != null) return;
        owner = tag;
        chip = new Chip(editor, (BitmapDrawable) top);
        chip.tint(accent);
        editor.setCompoundDrawables(null, chip, null, null);
    }

    void restore() {
        if (chip == null) return;
        Drawable[] icons = editor.getCompoundDrawables();
        if (icons[1] == chip) {
            editor.setCompoundDrawables(icons[0], chip.original, icons[2], icons[3]);
        }
        chip = null;
        owner = null;
    }

    // Share the bitmap without modifying QQ's original pixels or sampling text.
    private static final class Chip extends BitmapDrawable {
        final BitmapDrawable original;
        private final Path outline = new Path();
        private final Paint wash = new Paint(Paint.ANTI_ALIAS_FLAG);

        Chip(EditText editor, BitmapDrawable original) {
            super(editor.getResources(), original.getBitmap());
            this.original = original;
            setBounds(original.getBounds());
        }

        @Override protected void onBoundsChange(Rect bounds) {
            super.onBoundsChange(bounds);
            outline.rewind();
            float radius = Math.min(bounds.width(), bounds.height()) * .5f;
            outline.addRoundRect(bounds.left, bounds.top, bounds.right, bounds.bottom,
                    radius, radius, Path.Direction.CW);
        }

        void tint(int accent) {
            int color = (accent & 0xffffff) | 0x10000000;
            if (wash.getColor() == color) return;
            wash.setColor(color);
            invalidateSelf();
        }

        @Override public void draw(Canvas canvas) {
            int save = canvas.save();
            try {
                canvas.clipPath(outline);
                super.draw(canvas);
                canvas.drawPath(outline, wash);
            } finally {
                canvas.restoreToCount(save);
            }
        }
    }
}
