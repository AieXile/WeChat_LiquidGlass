package io.github.liuran001.mmliquidglass;

import android.graphics.*;
import android.view.View;
import android.view.ViewGroup;

// Only record the strip behind the toolbar. Never draw its parent or the toolbar itself.
@android.annotation.TargetApi(31)
final class ScrollEdge {
    private final View bar, wallpaper;
    private final View decor;
    // AppCompat clips the toolbar at the inset. Continue the same strip in
    // this window's overlay, underneath the system clock and status icons.
    private final android.graphics.drawable.Drawable status = new android.graphics.drawable.Drawable() {
        @Override public void draw(Canvas canvas) {
            if (!canvas.isHardwareAccelerated() || !bar.isShown() || failed || !raw.hasDisplayList()) return;
            int save = canvas.save();
            canvas.clipRect(getBounds());
            canvas.translate(getBounds().left, getBounds().bottom);
            paintStrip(canvas);
            canvas.restoreToCount(save);
        }
        @Override public void setColorFilter(ColorFilter filter) {}
        @Override public void setAlpha(int alpha) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    };
    private final ViewGroup messages;
    private final int[] origin = new int[2], pos = new int[2];
    private final RenderNode raw = new RenderNode("chat top strip");
    private final RenderNode[] blur = new RenderNode[3];
    private final Paint mask = new Paint(), veil = new Paint();
    private final Shader[] ramps = new Shader[3];
    private int width, height, previousY, previousChild, statusHeight;
    private final Paint rowFade = new Paint();
    private boolean dirty = true, failed;
    final int pad;
    boolean recorded;

    ScrollEdge(View bar, View wallpaper, ViewGroup messages, float dp) {
        this.bar = bar;
        decor = bar.getRootView();
        this.wallpaper = wallpaper;
        this.messages = messages;
        pad = Math.round(58 * dp);
        rowFade.setBlendMode(BlendMode.DST_IN);
        mask.setBlendMode(BlendMode.DST_IN);

        float[] radii = {3, 7, 13};
        for (int i = 0; i < blur.length; i++) {
            float radius = radii[i] * dp;
            blur[i] = new RenderNode("chat edge " + i);
            blur[i].setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP));
        }
        decor.getOverlay().add(status);
    }

    boolean changed() {
        if (failed) return false;
        bar.getLocationInWindow(origin);
        int yInset = Math.min(pad, Math.max(0, origin[1]));
        status.setBounds(origin[0], origin[1]-yInset, origin[0]+bar.getWidth(), origin[1]);
        if (statusHeight != yInset) dirty = true;
        if (bar.getWidth() != width || bar.getHeight() != height || (wallpaper != null && wallpaper.isDirty())) dirty = true;
        if (messages != null) {
            View first = messages.getChildAt(0);
            if (first != null) first.getLocationInWindow(pos);
            int y = first == null ? 0 : pos[1];
            int id = System.identityHashCode(first);
            if (previousY != y || previousChild != id || messages.isDirty()) dirty = true;
            previousY = y;
            previousChild = id;
        }
        if (dirty) status.invalidateSelf();
        return dirty;
    }

    RenderNode draw(Canvas c, boolean dark) {
        recorded = false;
        if (failed || bar.getWidth() == 0 || bar.getHeight() == 0) return null;
        int save = c.save();
        try {
            if (dirty || !raw.hasDisplayList()) record(dark);
            c.clipRect(0,0,width,height);
            paintStrip(c);
            return raw;
        } catch (RuntimeException e) {
            failed = true;
            LiquidGlassModule.logErr("chat top blur unavailable",e);
            return null;
        } finally {
            c.restoreToCount(save);
        }
    }

    void detach() {
        decor.getOverlay().remove(status);
    }

    private void paintStrip(Canvas c) {
        c.translate(-pad,-pad);
        c.drawRenderNode(raw);
        for (int i = 0; i < blur.length; i++) {
            int layer = c.saveLayer(pad,0,pad+width,pad+height,null);
            c.drawRenderNode(blur[i]);
            mask.setShader(ramps[i]);
            c.drawRect(pad,0,pad+width,pad+height,mask);
            c.restoreToCount(layer);
        }
        c.drawRect(pad,0,pad+width,pad+height,veil);

    }

    private void record(boolean dark) {
        boolean resize = width != bar.getWidth() || height != bar.getHeight();
        width = bar.getWidth();
        height = bar.getHeight();
        bar.getLocationInWindow(origin);
        int status = Math.max(0, Math.min(pad, origin[1]));
        resize |= status != statusHeight;
        statusHeight = status;
        int w = width + 2*pad, h = height + 2*pad;
        raw.setPosition(0,0,w,h);
        RecordingCanvas c = raw.beginRecording(w,h);
        try {
            c.drawColor(dark ? 0xff111111 : 0xffededed);
            c.translate(pad,pad);
            if (wallpaper != null && wallpaper.isShown()) drawAtPosition(c,wallpaper);
            if (resize) {
                // Fade message ink at the title without blurring or washing out the wallpaper.
                rowFade.setShader(new LinearGradient(0,0,0,height,
                        new int[]{0x22000000,0x37000000,0x8a000000,0xff000000},
                        new float[]{0,.55f,.8f,1},Shader.TileMode.CLAMP));
            }
            if (messages != null && messages.isShown()) {
                int layer = c.saveLayer(0,-pad,width,height+pad,null);

                for (int i = 0; i < messages.getChildCount(); i++) {
                    View child = messages.getChildAt(i);
                    if (child.getVisibility() == View.VISIBLE && child.getAlpha() > 0) drawAtPosition(c, child);
                }
                c.drawRect(0,-pad,width,height+pad,rowFade);
                c.restoreToCount(layer);
            }
        } finally {
            raw.endRecording();
        }
        if (resize) {
            float start = pad - statusHeight;
            float span = statusHeight + height * .34f;
            for (int i = 0; i < blur.length; i++) {
                blur[i].setPosition(0,0,w,h);
                RecordingCanvas b = blur[i].beginRecording(w,h);
                try { b.drawRenderNode(raw); } finally { blur[i].endRecording(); }
                float end = start + span * (1f - i * .17f);
                ramps[i] = new LinearGradient(0,end-span*.54f,0,end,
                        0xff000000,0,Shader.TileMode.CLAMP);
            }
            int color = dark ? 0x00111111 : 0x00ededed;
            veil.setShader(new LinearGradient(0,start,0,start+span,
                    new int[]{color|0xfa000000,color|0xbe000000,color|0x45000000,color},
                    new float[]{0,.36f,.73f,1},Shader.TileMode.CLAMP));
        }
        dirty = false;
        recorded = true;
    }

    private void drawAtPosition(Canvas c, View source) {
        source.getLocationInWindow(pos);
        int y = pos[1] - origin[1];

        if (y >= height + pad || y + source.getHeight() <= -pad) return;
        int save = c.save();
        c.translate(pos[0]-origin[0],y);
        source.draw(c);
        c.restoreToCount(save);
    }
}
