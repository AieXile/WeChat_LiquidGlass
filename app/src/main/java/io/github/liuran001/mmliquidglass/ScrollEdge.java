package io.github.liuran001.mmliquidglass;

import android.graphics.*;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;

// Only record the strip behind the toolbar. Never draw its parent or the toolbar itself.
@android.annotation.TargetApi(31)
final class ScrollEdge {
    private final View bar, wallpaper;
    private final View decor;
    private final View localHost;
    private View statusHost;
    private View clippedStatusBar;
    private final Rect emptyClip = new Rect();
    private final Rect currentClip = new Rect();
    private boolean moving;
    private final float[] translation = new float[2];
    private final android.graphics.drawable.Drawable status = new android.graphics.drawable.Drawable() {
        @Override public void draw(Canvas canvas) {
            if (statusHost == null || !canvas.isHardwareAccelerated() || failed || !raw.hasDisplayList()) return;
            if (localHost != null) {
                // QQ marks the ancestor GONE before its last animated draw.
                // The local overlay shares that ancestor's transform. Keep
                // painting its recorded strip until the glass is detached.
                if (bar.getParent() != localHost || bar.getVisibility() != View.VISIBLE) return;
                int save = canvas.save();
                canvas.translate(bar.getX() - localHost.getScrollX(), bar.getY() - localHost.getScrollY());
                paintStatus(canvas);
                canvas.restoreToCount(save);
                return;
            }
            if (!bar.isShown()) return;
            // SwipeBackLayout advances its scroll after pre-draw. Sample the
            // toolbar again here to avoid showing the previous frame's offset.
            bar.getLocationInWindow(pos);
            if (moving && !readTranslation()) return;
            int save = canvas.save();
            if (moving) canvas.translate(translation[0], translation[1]);
            if (statusHost != decor) {
                statusHost.getLocationInWindow(origin);
                canvas.translate(-origin[0], -origin[1]);
            }
            canvas.translate(pos[0], pos[1]);
            paintStatus(canvas);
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
    private long chatStripKey;
    private boolean chatStripVisible;
    private boolean dirty = true, failed, lastDark;
    boolean sampledHorizontalScroll;
    final int pad;

    ScrollEdge(View bar, View wallpaper, ViewGroup messages, float dp) {
        this(bar, wallpaper, messages, dp, null);
    }

    // WeChat can bind the header before the first RecyclerView layout, then fade
    // in the rows without changing the first child's identity or scroll position.
    // Re-sample once after the entrance, even if no further input drives a frame.
    private final Runnable finishEntrance = this::refreshStrip;

    private void refreshStrip() {
        if (failed || !bar.isAttachedToWindow()) return;
        dirty = true;
        status.invalidateSelf();
        bar.invalidate();
    }

    // QQ keeps its status inset inside the title's parent. Keep the strip
    // there so a pushed fragment or drawer covers it along with the title.
    ScrollEdge(View bar, View wallpaper, ViewGroup messages, float dp, View localHost) {
        this.bar = bar;
        decor = bar.getRootView();
        this.localHost = localHost;
        this.wallpaper = wallpaper;
        this.messages = messages;
        pad = Math.round(58 * dp);
        mask.setBlendMode(BlendMode.DST_IN);

        float[] radii = {2.2f, 5.5f, 11};
        for (int i = 0; i < blur.length; i++) {
            float radius = radii[i] * dp;
            blur[i] = new RenderNode("chat edge " + i);
            blur[i].setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP));
        }
    }

    // Decor draws its overlay after the children. Only then does the animated
    // ancestor's RenderNode contain this frame's legacy TranslateAnimation.
    // Property translations and scroll are already in getLocationInWindow().
    private boolean readTranslation() {
        translation[0] = translation[1] = 0f;
        for (View v = bar; v != decor && v.getParent() instanceof View; v = (View) v.getParent()) {
            Animation motion = v.getAnimation();
            if (motion == null || !motion.willChangeTransformationMatrix()) continue;
            Matrix matrix = v.getAnimationMatrix();
            if (matrix == null) {
                if (!motion.hasEnded()) return false;
                continue;
            }
            matrix.mapPoints(translation);
        }
        return true;
    }

    private View statusTarget() {
        if (localHost != null) return localHost;
        boolean wasMoving = moving;
        boolean scrollPending = false;
        // Put the strip behind the viewer before its first frame. Android's
        // statusBarBackground can still be fading out after the preview starts.
        View target = decor;
        moving = false;
        for (View v = bar; v != decor && v.getParent() instanceof View; v = (View) v.getParent()) {
            if (v.getVisibility() != View.VISIBLE || v.getAlpha() <= 0f) return null;
            if (v.getClass().getName().equals("com.tencent.mm.ui.tools.TestTimeForChatting")
                    && WeChatLayout.coveredByPreview(v)) target = v;
            Animation motion = v.getAnimation();
            if (motion != null && !motion.hasEnded()) moving = true;
            if (v.isDirty() && v.getClass().getName().endsWith(".SwipeBackLayout")) scrollPending = true;
        }
        // Re-record the overlay on the last frame too, clearing its old offset.
        if (moving || wasMoving || scrollPending) status.invalidateSelf();
        return bar.isShown() ? target : null;
    }

    // The system color view can outlive the switch to the chat overlay by a
    // few frames. Leave its visibility and alpha animation entirely to Android.
    private void updateStatusBarClip(boolean preview) {
        if (clippedStatusBar != null && (!preview || clippedStatusBar.getParent() != decor)) {
            if (clippedStatusBar.getClipBounds(currentClip) && currentClip.equals(emptyClip)) {
                clippedStatusBar.setClipBounds(null);
            }
            clippedStatusBar = null;
        }
        if (!preview || clippedStatusBar != null) return;
        View background = decor.findViewById(android.R.id.statusBarBackground);
        if (background == null || background.getParent() != decor || background.getClipBounds(currentClip)) return;
        background.setClipBounds(emptyClip);
        clippedStatusBar = background;
        LiquidGlassModule.log(android.util.Log.DEBUG, "Preview clipped system bar background");
    }

    private void setStatusHost(View target) {
        if (localHost == null) updateStatusBarClip(target != null && target != decor);
        if (statusHost == target) return;
        if (localHost == null && target != null && target != decor) {
            LiquidGlassModule.log(android.util.Log.DEBUG, "Status strip behind preview");
        } else if (target == decor && statusHost != null) {
            LiquidGlassModule.log(android.util.Log.DEBUG, "Status strip back on window");
        }
        if (statusHost != null) statusHost.getOverlay().remove(status);
        statusHost = target;
        if (target != null) target.getOverlay().add(status);
    }

    // Only WeChat calls this overload. Track the rows under the glass, not
    // message data. RecyclerView can keep the same first child across a rebind.
    boolean changed() {
        if (failed) return false;
        boolean visible = bar.isShown() && messages != null && messages.isShown();
        boolean wasMoving = moving;
        if (visible != chatStripVisible) {
            chatStripVisible = visible;
            bar.removeCallbacks(finishEntrance);
            if (visible) bar.postOnAnimationDelayed(finishEntrance, 450);
            dirty = true;
        }
        if (visible) {
            bar.getLocationInWindow(origin);
            messages.getLocationInWindow(pos);
            int top = pos[1] - origin[1] - messages.getScrollY();
            int bottom = bar.getHeight() + pad;
            int count = messages.getChildCount();
            long key = count;
            for (int i = 0; i < count; i++) {
                View child = messages.getChildAt(i);
                float y = top + child.getY();
                if (child.getVisibility() != View.VISIBLE || child.getAlpha() <= 0f
                        || y >= bottom || y + child.getHeight() <= -pad) continue;
                key = 31 * key + System.identityHashCode(child);
                key = 31 * key + Math.round(y);
                key = 31 * key + child.getHeight();
                key = 31 * key + Float.floatToIntBits(child.getAlpha());
                key = 31 * key + (child.isDirty() ? 1 : 0);
            }
            if (chatStripKey != key) dirty = true;
            chatStripKey = key;
        }
        changed(false);
        if (wasMoving && !moving && visible) refreshStrip();
        return dirty;
    }

    boolean changed(boolean messageScrollChanged) {
        if (failed) return false;
        dirty |= messageScrollChanged;
        bar.getLocationInWindow(origin);
        int yInset = Math.min(pad, Math.max(0, localHost == null ? origin[1] : bar.getTop()));
        int x = localHost == null ? origin[0] : bar.getLeft();
        int y = localHost == null ? origin[1] : bar.getTop();
        Rect bounds = status.getBounds();
        if (bounds.left != x || bounds.top != y - yInset || bounds.right != x + bar.getWidth()
                || bounds.bottom != y) {
            status.setBounds(x, y - yInset, x + bar.getWidth(), y);
            status.invalidateSelf();
        }
        setStatusHost(yInset > 0 && bar.getWidth() > 0 ? statusTarget() : null);
        if (statusHeight != yInset) dirty = true;
        if (bar.getWidth() != width || bar.getHeight() != height || (wallpaper != null && wallpaper.isDirty())) dirty = true;
        if (messages != null) {
            View first = messages.getChildAt(0);
            if (first != null) first.getLocationInWindow(pos);
            int firstY = first == null ? 0 : pos[1];
            int id = System.identityHashCode(first);
            if (previousY != firstY || previousChild != id || messages.isDirty()) dirty = true;
            previousY = firstY;
            previousChild = id;
        }
        if (dirty) status.invalidateSelf();
        return dirty;
    }

    RenderNode draw(Canvas c, boolean dark) {
        if (failed || bar.getWidth() == 0 || bar.getHeight() == 0) return null;
        int save = c.save();
        try {
            boolean retained = localHost != null && !bar.isShown() && raw.hasDisplayList();
            if (!retained && (dirty || lastDark != dark || !raw.hasDisplayList())) record(dark);
            c.clipRect(0,0,width,height);
            c.translate(-pad, -pad);
            c.drawRenderNode(raw);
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
        bar.removeCallbacks(finishEntrance);
        setStatusHost(null);
    }

    private void paintStatus(Canvas c) {
        if (statusHeight <= 0) return;
        c.clipRect(0, -statusHeight, width, 0);
        c.translate(-pad,-pad);
        c.drawRenderNode(raw);
        for (int i = 0; i < blur.length; i++) {
            int layer = c.saveLayer(pad,pad-statusHeight,pad+width,pad,null);
            c.drawRenderNode(blur[i]);
            mask.setShader(ramps[i]);
            c.drawRect(pad,pad-statusHeight,pad+width,pad,mask);
            c.restoreToCount(layer);
        }
        c.drawRect(pad,pad-statusHeight,pad+width,pad,veil);

    }

    private void record(boolean dark) {
        boolean resize = width != bar.getWidth() || height != bar.getHeight();
        width = bar.getWidth();
        height = bar.getHeight();
        bar.getLocationInWindow(origin);
        int status = Math.max(0, Math.min(pad, localHost == null ? origin[1] : bar.getTop()));
        resize |= status != statusHeight;
        statusHeight = status;
        int w = width + 2*pad, h = height + 2*pad;
        raw.setPosition(0,0,w,h);
        RecordingCanvas c = raw.beginRecording(w,h);
        sampledHorizontalScroll = false;
        try {
            if (localHost == null) c.drawColor(dark ? 0xff111111 : 0xffededed);
            c.translate(pad,pad);
            if (wallpaper != null && wallpaper.isShown()) drawAtPosition(c,wallpaper);
            // Draw the unfiltered backdrop under the title and both button lenses.
            if (messages != null && messages.isShown()) {
                for (int i = 0; i < messages.getChildCount(); i++) {
                    View child = messages.getChildAt(i);
                    if (child.getVisibility() == View.VISIBLE && child.getAlpha() > 0) drawAtPosition(c, child);
                }
            }
        } finally {
            raw.endRecording();
        }
        if (resize) {
            float[] starts = {.56f, .28f, 0f};
            float[] ends = {1f, .85f, .58f};
            for (int i = 0; i < blur.length; i++) {
                blur[i].setPosition(0,0,w,h);
                RecordingCanvas b = blur[i].beginRecording(w,h);
                try { b.drawRenderNode(raw); } finally { blur[i].endRecording(); }
                float span = Math.max(1, statusHeight);
                ramps[i] = new LinearGradient(0,pad-span*(1-starts[i]),0,pad-span*(1-ends[i]),
                        0xff000000,0,Shader.TileMode.CLAMP);
            }
        }
        if (resize || lastDark != dark) {
            lastDark = dark;
            // End both tint and blur at the top edge of the native toolbar.
            float start = pad - Math.max(1, statusHeight);
            float end = pad;
            int color = dark ? 0x00111111 : 0x00ededed;
            veil.setShader(new LinearGradient(0,start,0,end,
                    localHost == null ? new int[]{color|0x85000000,color|0x62000000,color|0x30000000,color}
                            : new int[]{color|0x28000000,color|0x18000000,color|0x0a000000,color},
                    new float[]{0,.36f,.76f,1},Shader.TileMode.CLAMP));
        }
        dirty = false;
    }

    private void drawAtPosition(Canvas c, View source) {
        source.getLocationInWindow(pos);
        int y = pos[1] - origin[1];

        if (y >= height + pad || y + source.getHeight() <= -pad) return;
        int save = c.save();
        int scrollX = localHost != null && source != wallpaper ? source.getScrollX() : 0;
        if (scrollX != 0 && y < height && y + source.getHeight() > -statusHeight) sampledHorizontalScroll = true;
        c.translate(QQChatLayout.messageX(pos[0], origin[0], scrollX), y);
        source.draw(c);
        c.restoreToCount(save);
    }
}
