package io.github.liuran001.mmliquidglass;

import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/* JADX INFO: loaded from: classes.dex */
final class WeChatComposer extends Drawable {
    private static final String FOOTER_CLASS = "com.tencent.mm.pluginsdk.ui.chat.ChatFooter";
    private static final Set<View> WATCHED = Collections.newSetFromMap(new WeakHashMap());
    private static final float WIDTH_FRACTION = 0.78f;
    private final ImageView add;
    private final View backing;
    private final RectF bounds;
    private final RectF centerBounds;
    private final float density;
    private final ImageView emoji;
    private final View field;
    private final View fieldSurface;
    private final float[] origin;
    private Drawable originalBacking;
    private Drawable originalField;
    private Drawable originalFieldSurface;
    private Drawable originalFrame;
    private final int originalFrameEnd;
    private final int originalFrameStart;
    private Drawable originalRecord;
    private Drawable originalRow;
    private final Path outline;
    private final Paint paint = new Paint(1);
    private final ViewGroup panel;
    private final Button record;
    private final RippleDrawable recordRipple;
    private final GlassMaterial.Rim rim;
    private final ViewGroup row;
    private final View rowFrame;
    private final Paint shadow;
    private boolean styled;
    private final ImageView toggle;
    private ValueAnimator transition;
    private boolean voiceMode;
    private float voiceProgress;

    @Override // android.graphics.drawable.Drawable
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    @Override // android.graphics.drawable.Drawable
    public void setAlpha(int i) {
    }

    @Override // android.graphics.drawable.Drawable
    public void setColorFilter(ColorFilter colorFilter) {
    }

    static void watch(View view) {
        if (WATCHED.add(view)) {
            int identifier = view.getResources().getIdentifier("qhl", "id", HostApp.WECHAT.pkg);
            if (identifier == 0) {
                return;
            }
            ViewTreeObserver viewTreeObserver = view.getViewTreeObserver();
            ComposerWatcher composerWatcher = new ComposerWatcher(view, identifier);
            viewTreeObserver.addOnGlobalLayoutListener(composerWatcher);
            viewTreeObserver.addOnPreDrawListener(composerWatcher);
        }
    }

    private static final class ComposerWatcher implements ViewTreeObserver.OnGlobalLayoutListener, ViewTreeObserver.OnPreDrawListener {
        private WeChatComposer composer;
        private final View decor;
        private final int rowId;

        ComposerWatcher(View view, int i) {
            this.decor = view;
            this.rowId = i;
        }

        @Override // android.view.ViewTreeObserver.OnGlobalLayoutListener
        public void onGlobalLayout() {
            WeChatComposer weChatComposer = this.composer;
            if (weChatComposer != null) {
                if (weChatComposer.row.isAttachedToWindow() && this.composer.row.isShown()) {
                    this.composer.refresh();
                    return;
                } else {
                    this.composer.restore();
                    this.composer = null;
                }
            }
            View viewFindViewById = this.decor.findViewById(this.rowId);
            if ((viewFindViewById instanceof ViewGroup) && viewFindViewById.isShown()) {
                for (ViewParent parent = viewFindViewById.getParent(); parent instanceof View; parent = parent.getParent()) {
                    if (parent.getClass().getName().equals(WeChatComposer.FOOTER_CLASS)) {
                        WeChatComposer weChatComposerBind = WeChatComposer.bind((ViewGroup) viewFindViewById, (ViewGroup) parent);
                        this.composer = weChatComposerBind;
                        if (weChatComposerBind != null) {
                            weChatComposerBind.refresh();
                            return;
                        }
                        return;
                    }
                }
            }
        }

        @Override // android.view.ViewTreeObserver.OnPreDrawListener
        public boolean onPreDraw() {
            WeChatComposer weChatComposer = this.composer;
            if (weChatComposer == null || !weChatComposer.styled || !this.composer.row.isShown()) {
                return true;
            }
            this.composer.updateSurfaces();
            return true;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static WeChatComposer bind(ViewGroup viewGroup, ViewGroup viewGroup2) {
        View view;
        View viewFind = find(viewGroup, "o44");
        View viewFind2 = viewFind == null ? null : find(viewFind, "d9e");
        View viewFind3 = find(viewGroup, "p6x");
        View viewFind4 = find(viewGroup, "bpe");
        View viewFind5 = find(viewGroup, "bqr");
        View viewFind6 = find(viewGroup, "bjz");
        if (!(viewFind instanceof ViewGroup) || !(viewFind2 instanceof ViewGroup) || !(viewFind3 instanceof Button) || viewFind.getParent() != viewFind3.getParent() || !(viewFind4 instanceof ImageView) || !(viewFind5 instanceof ImageView) || !(viewFind6 instanceof ImageView) || !(viewGroup.getLayoutParams() instanceof LinearLayout.LayoutParams) || !(viewGroup.getParent() instanceof LinearLayout) || find(viewGroup2, "bl9") != (view = (View) viewGroup.getParent())) {
            return null;
        }
        View viewFind7 = find(viewGroup2, "bl8");
        View viewFind8 = find(viewGroup2, "bkc");
        if ((viewFind7 instanceof ViewGroup) && (viewFind8 instanceof ViewGroup)) {
            return new WeChatComposer(viewGroup, viewFind, viewFind2, (Button) viewFind3, (ImageView) viewFind4, (ImageView) viewFind5, (ImageView) viewFind6, view, viewFind7, (ViewGroup) viewFind8);
        }
        return null;
    }

    private static View find(View view, String str) {
        int identifier = view.getResources().getIdentifier(str, "id", HostApp.WECHAT.pkg);
        if (identifier == 0) {
            return null;
        }
        return view.findViewById(identifier);
    }

    private WeChatComposer(ViewGroup viewGroup, View view, View view2, Button button, ImageView imageView, ImageView imageView2, ImageView imageView3, View view3, View view4, ViewGroup viewGroup2) {
        Paint paint = new Paint(1);
        this.shadow = paint;
        this.bounds = new RectF();
        this.outline = new Path();
        this.origin = new float[2];
        this.centerBounds = new RectF();
        this.row = viewGroup;
        this.field = view;
        this.fieldSurface = view2;
        this.record = button;
        this.toggle = imageView;
        this.emoji = imageView2;
        this.add = imageView3;
        this.rowFrame = view3;
        this.backing = view4;
        this.panel = viewGroup2;
        this.originalFrameStart = view3.getPaddingStart();
        this.originalFrameEnd = view3.getPaddingEnd();
        float f = viewGroup.getResources().getDisplayMetrics().density;
        this.density = f;
        this.rim = Build.VERSION.SDK_INT >= 31 ? new GlassMaterial.Rim(f) : null;
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(-1);
        gradientDrawable.setCornerRadius(24.0f * f);
        this.recordRipple = new RippleDrawable(ColorStateList.valueOf(603979776), null, gradientDrawable);
        paint.setColor(318767104);
        paint.setShadowLayer(2.0f * f, 0.0f, f, 402653184);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void refresh() {
        boolean z = this.record.getVisibility() == View.VISIBLE;
        boolean z2 = this.field.getVisibility() == View.VISIBLE;
        if (this.row.isShown()) {
            if (!this.toggle.isShown() || !this.emoji.isShown()) {
                restore();
                return;
            }
            if (z == z2) {
                return;
            }
            if (!this.styled) {
                this.originalRow = this.row.getBackground();
                this.originalFrame = this.rowFrame.getBackground();
                this.originalBacking = this.backing.getBackground();
                this.originalField = this.field.getBackground();
                this.originalFieldSurface = this.fieldSurface.getBackground();
                this.originalRecord = this.record.getBackground();
                this.voiceMode = z;
                this.voiceProgress = z ? 1.0f : 0.0f;
                this.styled = true;
            } else if (this.voiceMode != z) {
                this.voiceMode = z;
                ValueAnimator valueAnimator = this.transition;
                if (valueAnimator != null) {
                    valueAnimator.cancel();
                }
                ValueAnimator valueAnimatorOfFloat = ValueAnimator.ofFloat(this.voiceProgress, z ? 1.0f : 0.0f);
                this.transition = valueAnimatorOfFloat;
                valueAnimatorOfFloat.setDuration(190L);
                this.transition.addUpdateListener(new WeChatComposer$$ExternalSyntheticLambda0(this));
                this.transition.start();
            }
            int width = this.rowFrame.getWidth();
            if (width > 0) {
                int iRound = Math.round(width * 0.22000003f * 0.5f);
                setFrameInsets(iRound, iRound);
            }
            updateSurfaces();
            invalidateSelf();
        }
    }

    /* JADX INFO: renamed from: lambda$refresh$0$io-github-liuran001-mmliquidglass-WeChatComposer, reason: not valid java name */
    /* synthetic */ void m38x85a3f8b3(ValueAnimator valueAnimator) {
        this.voiceProgress = ((Float) valueAnimator.getAnimatedValue()).floatValue();
        invalidateSelf();
    }

    private void setFrameInsets(int i, int i2) {
        if (this.rowFrame.getPaddingStart() == i && this.rowFrame.getPaddingEnd() == i2) {
            return;
        }
        View view = this.rowFrame;
        view.setPaddingRelative(i, view.getPaddingTop(), i2, this.rowFrame.getPaddingBottom());
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateSurfaces() {
        if (this.row.getBackground() != this) {
            this.originalRow = this.row.getBackground();
            replaceBackground(this.row, this);
        }
        if (this.rowFrame.getBackground() != null) {
            this.originalFrame = this.rowFrame.getBackground();
            replaceBackground(this.rowFrame, null);
        }
        Drawable background = this.backing.getBackground();
        if (background != null) {
            this.originalBacking = background;
        }
        Drawable drawable = hasVisiblePanelContent() ? this.originalBacking : null;
        if (background != drawable) {
            replaceBackground(this.backing, drawable);
        }
        if (this.field.getBackground() != null) {
            this.originalField = this.field.getBackground();
            replaceBackground(this.field, null);
        }
        if (this.fieldSurface.getBackground() != null) {
            this.originalFieldSurface = this.fieldSurface.getBackground();
            replaceBackground(this.fieldSurface, null);
        }
        if (this.record.getBackground() != this.recordRipple) {
            this.originalRecord = this.record.getBackground();
            replaceBackground(this.record, this.recordRipple);
        }
    }

    private boolean hasVisiblePanelContent() {
        if (!this.panel.isShown()) {
            return false;
        }
        for (int i = 0; i < this.panel.getChildCount(); i++) {
            View childAt = this.panel.getChildAt(i);
            if (childAt.getVisibility() == View.VISIBLE && childAt.getAlpha() > 0.0f && childAt.getWidth() > 0 && childAt.getHeight() > 0) {
                return true;
            }
        }
        return false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void restore() {
        Drawable drawable;
        Drawable drawable2;
        if (this.styled) {
            ValueAnimator valueAnimator = this.transition;
            if (valueAnimator != null) {
                valueAnimator.cancel();
            }
            if (this.row.getBackground() == this) {
                replaceBackground(this.row, this.originalRow);
            }
            setFrameInsets(this.originalFrameStart, this.originalFrameEnd);
            if (this.rowFrame.getBackground() == null && (drawable2 = this.originalFrame) != null) {
                replaceBackground(this.rowFrame, drawable2);
            }
            if (this.backing.getBackground() == null && (drawable = this.originalBacking) != null) {
                replaceBackground(this.backing, drawable);
            }
            if (this.field.getBackground() == null) {
                replaceBackground(this.field, this.originalField);
            }
            if (this.fieldSurface.getBackground() == null) {
                replaceBackground(this.fieldSurface, this.originalFieldSurface);
            }
            if (this.record.getBackground() == this.recordRipple) {
                replaceBackground(this.record, this.originalRecord);
            }
            this.styled = false;
        }
    }

    private static void replaceBackground(View view, Drawable drawable) {
        int paddingStart = view.getPaddingStart();
        int paddingTop = view.getPaddingTop();
        int paddingEnd = view.getPaddingEnd();
        int paddingBottom = view.getPaddingBottom();
        view.setBackground(drawable);
        if (paddingStart == view.getPaddingStart() && paddingTop == view.getPaddingTop() && paddingEnd == view.getPaddingEnd() && paddingBottom == view.getPaddingBottom()) {
            return;
        }
        view.setPaddingRelative(paddingStart, paddingTop, paddingEnd, paddingBottom);
    }

    @Override // android.graphics.drawable.Drawable
    public void draw(Canvas canvas) {
        View view = this.voiceMode ? this.record : this.field;
        if (view.getWidth() > 0 && view.getHeight() > 0 && ViewGeom.drawingPositionIn(view, this.row, this.origin)) {
            RectF rectF = this.centerBounds;
            float[] fArr = this.origin;
            float f = fArr[0];
            rectF.set(f, fArr[1], view.getWidth() + f, this.origin[1] + view.getHeight());
        }
        if (this.centerBounds.isEmpty() || !ViewGeom.drawingPositionIn(this.emoji, this.row, this.origin)) {
            return;
        }
        float f2 = this.centerBounds.left;
        float f3 = this.centerBounds.top;
        float f4 = this.centerBounds.right;
        float width = this.origin[0] + this.emoji.getWidth();
        float fMax = Math.max(this.density * 2.0f, (this.origin[0] - f4) * 0.5f);
        boolean z = (this.row.getResources().getConfiguration().uiMode & 48) == 32;
        drawGlass(canvas, f2, f3, f4 + (((width + fMax) - f4) * (1.0f - this.voiceProgress)), this.centerBounds.bottom, z, 1.0f);
        drawButton(canvas, this.emoji, z, this.voiceProgress);
        drawButton(canvas, this.toggle, z, 1.0f);
        if (this.add.isShown()) {
            drawButton(canvas, this.add, z, 1.0f);
        }
    }

    private void drawButton(Canvas canvas, View view, boolean z, float f) {
        if (f <= 0.0f || !ViewGeom.drawingPositionIn(view, this.row, this.origin)) {
            return;
        }
        float width = this.origin[0] + (view.getWidth() / 2.0f);
        float height = this.origin[1] + (view.getHeight() / 2.0f);
        float fMin = (Math.min(view.getWidth(), view.getHeight()) / 2.0f) + (this.density * 2.0f);
        drawGlass(canvas, width - fMin, height - fMin, width + fMin, height + fMin, z, f);
    }

    private void drawGlass(Canvas canvas, float f, float f2, float f3, float f4, boolean z, float f5) {
        float f6 = f3 - f;
        float f7 = f4 - f2;
        float fMin = Math.min(f6, f7) / 2.0f;
        if (fMin <= 0.0f) {
            return;
        }
        this.bounds.set(f, f2, f3, f4);
        if (!z) {
            this.outline.rewind();
            this.outline.addRoundRect(this.bounds, fMin, fMin, Path.Direction.CW);
            int iSave = canvas.save();
            canvas.clipOutPath(this.outline);
            this.shadow.setAlpha(Math.round(19.0f * f5));
            canvas.drawRoundRect(this.bounds, fMin, fMin, this.shadow);
            canvas.restoreToCount(iSave);
        }
        this.paint.setStyle(Paint.Style.FILL);
        this.paint.setColor(GlassMaterial.surfaceColor(z));
        Paint paint = this.paint;
        paint.setAlpha(Math.round(paint.getAlpha() * f5));
        canvas.drawRoundRect(this.bounds, fMin, fMin, this.paint);
        this.paint.setStyle(Paint.Style.STROKE);
        this.paint.setStrokeWidth(this.density * 0.5f);
        this.paint.setColor(z ? 697932185 : 646218884);
        Paint paint2 = this.paint;
        paint2.setAlpha(Math.round(paint2.getAlpha() * f5));
        canvas.drawRoundRect(this.bounds, fMin, fMin, this.paint);
        if (this.rim != null) {
            int iSave2 = canvas.save();
            canvas.translate(f, f2);
            this.rim.draw(canvas, Math.round(f6), Math.round(f7), fMin, f5 * (z ? 0.48f : 0.88f));
            canvas.restoreToCount(iSave2);
        }
    }
}
