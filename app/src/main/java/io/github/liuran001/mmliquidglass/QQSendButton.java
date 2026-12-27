package io.github.liuran001.mmliquidglass;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.TextView;

// QQ owns the button, including its text for accessibility, enabled state,
// click handler and long press. Only replace the normal Send presentation.
final class QQSendButton extends Drawable {
    private final View button, row;
    private final float dp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrow = new Path();
    private final Spring active = new Spring(.86f, 440f, .002f, 0);
    private final Spring press = new Spring(.72f, 550f, .002f, 0);
    private Shader gradient;
    private int selection, arrowInk;
    private Drawable original;
    private ColorStateList textColors;
    private float baseX, appliedX;
    private float hitScale = 1;
    private boolean dark, installed;

    QQSendButton(View button, View row, float dp) {
        this.button = button;
        this.row = row;
        this.dp = dp;
        baseX = appliedX = button.getTranslationX();
        arrow.moveTo(0, 7.25f);
        arrow.lineTo(0, -7.25f);
        arrow.moveTo(-6.5f, -.75f);
        arrow.lineTo(0, -7.25f);
        arrow.lineTo(6.5f, -.75f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    void update(boolean night, float dt, boolean hasEffect, float radius) {
        if (!(button instanceof TextView)) return;
        TextView label = (TextView) button;
        CharSequence text = label.getText();
        if (!("发送".contentEquals(text) || "發送".contentEquals(text) || "Send".contentEquals(text))) {
            restore();
            return;
        }
        if (button.getWidth() == 0 || button.getHeight() == 0 || !button.isShown()) return;
        if (button.getBackground() != this) {
            original = button.getBackground();
            ViewGeom.replaceBackground(button, this);
        }
        if (!installed || label.getCurrentTextColor() != Color.TRANSPARENT) {
            textColors = label.getTextColors();
            label.setTextColor(Color.TRANSPARENT);
        }
        if (button.getParent() == row) {
            // The old text button is much wider than the arrow. When A is
            // present, free that space without reflowing the editor. Invert
            // only our horizontal transform when painting the round glyph.
            if (button.getScaleX() == hitScale && button.getPivotX() == button.getWidth() * .5f) {
                float scale = hasEffect ? QQChatLayout.sendHitWidth(button.getWidth(), dp) / button.getWidth() : 1;
                if (hitScale != scale) {
                    hitScale = scale;
                    button.setScaleX(scale);
                    invalidateSelf();
                }
            }
            if (button.getTranslationX() != appliedX) baseX = button.getTranslationX();
            float center = QQChatLayout.sendCenter(row.getWidth(), row.getHeight(), dp, radius,
                    row.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
            appliedX = center - button.getLeft() - button.getWidth() * .5f;
            if (button.getTranslationX() != appliedX) button.setTranslationX(appliedX);
        }
        float enabled = button.isEnabled() ? 1 : 0;
        if (!installed) active.snapTo(enabled);
        active.animateTo(enabled);
        press.animateTo(button.isPressed() ? 1 : 0);
        int color = GlassConfig.tabColor;
        boolean recolor = gradient == null || selection != color || dark != night;
        if (recolor) {
            selection = color;
            int tint = TabTint.sendTint(color, night);
            boolean custom = tint != TabTint.ORIGINAL;
            gradient = new LinearGradient(-10, -17, 8, 17,
                    custom ? TabTint.blend(tint, Color.WHITE, .14f) : 0xff36b9ff,
                    custom ? TabTint.blend(tint, Color.BLACK, .08f) : 0xff0873f2, Shader.TileMode.CLAMP);
            arrowInk = custom && Color.luminance(tint) >= .2f ? 0xff121212 : Color.WHITE;
        }
        boolean redraw = active.isRunning() || press.isRunning() || !installed || recolor;
        installed = true;
        dark = night;
        if (active.update(dt) | press.update(dt)) button.postInvalidateOnAnimation();
        if (redraw) invalidateSelf();
    }

    @Override public void draw(Canvas canvas) {
        int save = canvas.save();
        canvas.translate(getBounds().exactCenterX(), getBounds().exactCenterY());
        float scale = Math.min(dp, Math.min(getBounds().width(), getBounds().height()) / 36f)
                * (1 - .09f * press.value());
        canvas.scale(scale / hitScale, scale);
        float amount = Math.max(0, Math.min(1, active.value()));
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(dark ? 0x38bbc9dc : 0x242c486a);
        canvas.drawCircle(0, 0, 17, paint);
        if (amount > 0) {
            paint.setShader(gradient);
            paint.setAlpha(Math.round(amount * 255));
            canvas.drawCircle(0, 0, 17, paint);
            paint.setShader(null);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.35f);
        paint.setColor(TabTint.blend(dark ? 0xffadbfd1 : 0xff66758c, arrowInk, amount));
        canvas.drawPath(arrow, paint);
        canvas.restoreToCount(save);
    }

    void restore() {
        if (!installed) return;
        if (button.getScaleX() == hitScale && hitScale != 1) button.setScaleX(1);
        hitScale = 1;
        if (button.getTranslationX() == appliedX) button.setTranslationX(baseX);
        if (button.getBackground() == this) ViewGeom.replaceBackground(button, original);
        TextView label = (TextView) button;
        if (label.getCurrentTextColor() == Color.TRANSPARENT) label.setTextColor(textColors);
        installed = false;
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
