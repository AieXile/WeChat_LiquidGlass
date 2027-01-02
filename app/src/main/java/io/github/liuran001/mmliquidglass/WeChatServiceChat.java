package io.github.liuran001.mmliquidglass;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.RenderNode;
import android.graphics.RecordingCanvas;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.MotionEvent;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.IdentityHashMap;
import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;
import java.lang.ref.WeakReference;

/** Service/official-account conversation chrome. Never style wallet, WebView or payment dialogs.
 * Native menu entries, dividers, submenu clicks and editor switching remain owned by WeChat. */
final class WeChatServiceChat {
    private static final String ROOT = "com.tencent.mm.pluginsdk.ui.chat.ChattingUILayout";
    private static final String SCROLL = "com.tencent.mm.pluginsdk.ui.chat.ChattingScrollLayout";
    private static final String CONTENT = "com.tencent.mm.pluginsdk.ui.chat.ChattingContent";
    private static final String CUSTOM = "com.tencent.mm.ui.chatting.ChatFooterCustom";
    private static final String REGULAR = "com.tencent.mm.pluginsdk.ui.chat.ChatFooter";
    private static final String LIST = "com.tencent.mm.pluginsdk.ui.tools.ScrollControlRecyclerView";
    private static final String WRAPPER = "com.tencent.mm.ui.chatting.view.MMChattingListView";
    private final View decor;
    private ViewGroup activeRoot;
    private WeChatHeader header;
    private MenuSurface menu;
    private Backdrop backdrop;
    private static final WeakHashMap<ViewGroup, WeakReference<MenuSurface>> ACTIVE = new WeakHashMap<>();

    WeChatServiceChat(View decor) { this.decor = decor; }

    private static View byId(View root, String id) {
        int value = WeChatLayout.id(root, id);
        return value == 0 ? null : root.findViewById(value);
    }

    private record Page(ViewGroup root, ViewGroup content, ViewGroup messages, View wallpaper,
                        ViewGroup footer, ViewGroup hostFooter, boolean compact) {}

    private static Page locate(View decor) {
        View v = WeChatLayout.unique(decor, ROOT);
        if (!(v instanceof ViewGroup root) || !root.isShown() || WeChatLayout.coveredByPreview(root)) return null;
        View scroll = WeChatLayout.unique(root, SCROLL);
        if (!(scroll instanceof ViewGroup layout) || !layout.isShown()) return null;
        View nativeContent = WeChatLayout.unique(layout, CONTENT);
        if (!(nativeContent instanceof ViewGroup content) || !content.isShown() || content.getParent() != layout) return null;
        View list = WeChatLayout.unique(content, LIST);
        if (!(list instanceof ViewGroup) || !list.isShown()) list = WeChatLayout.unique(content, WRAPPER);
        if (!(list instanceof ViewGroup messages) || !messages.isShown() || messages.getWidth() <= 0 || messages.getHeight() <= 0) return null;
        View custom = WeChatLayout.unique(layout, CUSTOM);
        View regular = WeChatLayout.unique(layout, REGULAR);
        ViewGroup footer = null, hostFooter = null;
        boolean compact = false;
        if (custom instanceof ViewGroup group && group.getParent() == layout && group.isShown()
                && group.getWidth() > 0 && group.getHeight() > 0 && validMenu(group)) footer = hostFooter = group;
        if (footer == null && regular instanceof ViewGroup host && host.isShown()) {
            View full = byId(host, "qhl"), simple = byId(host, "qhk");
            // qhk is the separate official-account text input present in all nine samples.
            // Its control resource ids change by release, so match the exact child structure.
            if (full != null && full.isShown() && full.getHeight() > 0) return null;
            if (simple instanceof ViewGroup row && row.isShown() && row.getWidth() > 0
                    && row.getHeight() > 0 && validCompact(row)) {
                footer = row; hostFooter = host; compact = true;
            } else return null;
        }
        return new Page(root, content, messages, byId(content, "bk_"), footer, hostFooter, compact);
    }

    private static boolean validMenu(ViewGroup root) {
        View toggle = byId(root, "blq"), icon = byId(root, "blp"), items = byId(root, "bll");
        if (!(toggle instanceof LinearLayout) || toggle.getParent() != root
                || !(icon instanceof ImageView) || icon.getParent() != toggle
                || !(items instanceof LinearLayout list) || items.getParent() != root
                || list.getChildCount() == 0 || list.getChildCount() > 6) return false;
        int visible = 0;
        for (int i = 0; i < list.getChildCount(); i++) {
            View entry = list.getChildAt(i);
            if (!entry.isShown()) continue;
            View title = byId(entry, "bln");
            if (!(title instanceof TextView)) return false;
            visible++;
        }
        return visible > 0;
    }

    private static boolean validCompact(ViewGroup row) {
        if (!(row instanceof LinearLayout) || row.getChildCount() != 2
                || !(row.getChildAt(0) instanceof LinearLayout toggle)
                || !(row.getChildAt(1) instanceof LinearLayout field)
                || toggle.getChildCount() != 2 || !(toggle.getChildAt(0) instanceof ImageView)
                || !(toggle.getChildAt(1) instanceof ImageView) || field.getChildCount() < 3) return false;
        View editor = WeChatLayout.unique(field, "com.tencent.mm.ui.widget.cedit.api.MMFlexEditText");
        return editor != null && editor.getParent() == field;
    }

    static boolean recognizes(View decor) {
        Page page = locate(decor);
        return page != null && page.footer != null;
    }

    void refresh(boolean enabled) {
        Page page = enabled ? locate(decor) : null;
        if (page == null) { restore(); return; }
        if (activeRoot != page.root || (backdrop != null && (backdrop.content != page.content || backdrop.messages != page.messages))) {
            restore(); activeRoot = page.root;
        }
        if (backdrop == null) backdrop = new Backdrop(page);
        if (header != null && !header.attached()) { header.restore(); header = null; }
        if (header == null) {
            header = WeChatHeader.service(page.root, page.wallpaper, page.messages);
            if (header != null) HostDiagnostics.record(page.root, DiagnosticEvent.CHAT_BOUND, "服务号会话顶栏");
        }
        if (menu != null && (menu.footer != page.footer || menu.content != page.content
                || menu.messages != page.messages || menu.footer.getBackground() != menu)) {
            menu.restore(); menu = null;
        }
        if (menu == null && page.footer != null) {
            menu = new MenuSurface(page);
            HostDiagnostics.observeCapability(page.footer, CapabilityStore.CHAT);
            HostDiagnostics.record(page.footer, DiagnosticEvent.CHAT_BOUND, page.compact ? "服务号精简输入栏" : "服务号原生菜单栏");
        }
        if (menu != null) menu.refresh();
    }

    void beforeDraw() {
        if (backdrop == null) return;
        try { backdrop.update(header, menu == null ? null : menu.footer); }
        catch (RuntimeException | LinkageError failure) {
            restore();
            HostDiagnostics.error("服务号会话视口", failure);
        }
    }

    static void touch(ViewGroup view, MotionEvent event) {
        WeakReference<MenuSurface> ref = ACTIVE.get(view);
        MenuSurface surface = ref == null ? null : ref.get();
        if (surface != null) surface.touch(event);
    }

    void restore() {
        if (backdrop != null) { backdrop.restore(); backdrop = null; }
        if (menu != null) { menu.restore(); menu = null; }
        if (header != null) { header.restore(); header = null; }
        activeRoot = null;
    }

    private static final class Backdrop {
        final ViewGroup root, content, messages;
        final View wallpaper;
        final ChatViewport viewport;
        final ArrayList<ViewGroup> unclipped = new ArrayList<>(), padding = new ArrayList<>();
        final int[] cPos = new int[2], fPos = new int[2];
        boolean wallpaperResized;
        int wallpaperHeight, wallpaperTop, appliedHeight, appliedTop;
        int lastAbove=-1,lastBelow=-1;

        Backdrop(Page page) {
            root = page.root; content = page.content; messages = page.messages; wallpaper = page.wallpaper;
            viewport = ChatViewport.bind(messages);
        }

        void update(WeChatHeader header, View footer) {
            if (!content.isShown() || !root.isShown()) return;
            for (View v = messages; v instanceof ViewGroup group;) {
                unclip(group);
                if (v == content || !(v.getParent() instanceof View next)) break;
                v = next;
            }
            unclip(content);
            if (content.getParent() instanceof ViewGroup parent) unclip(parent);
            int above = WeChatLayout.chatTopInset(root, (View)content.getParent(), header != null);
            if (header != null && Build.VERSION.SDK_INT >= 31) {
                int actual=header.aboveContent(content);
                if (actual>0) above=actual;
            }
            int below = 0;
            if (footer != null && footer.isShown()) {
                footer.getLocationInWindow(fPos); content.getLocationInWindow(cPos);
                below = Math.max(0, fPos[1] + footer.getHeight() - cPos[1] - content.getHeight());
            }
            if (viewport != null) viewport.update(above, below);
            if (above!=lastAbove || below!=lastBelow) {
                lastAbove=above;lastBelow=below;
                HostDiagnostics.record(root,DiagnosticEvent.WX_STATE,
                        "服务号视口上扩="+above+" 下扩="+below+" 消息扩展="+(viewport!=null));
            }
            if (wallpaper == null || wallpaper.getParent() != content || wallpaper.getWidth() <= 0
                    || wallpaper.getHeight() <= 0 || !wallpaper.isShown()) return;
            if (!wallpaperResized || wallpaper.getHeight() != appliedHeight || wallpaper.getTop() != appliedTop) {
                wallpaperHeight = wallpaper.getHeight(); wallpaperTop = wallpaper.getTop();
            }
            int top = Math.min(wallpaperTop, -above);
            int height = Math.max(wallpaperHeight + wallpaperTop - top, content.getHeight() + below - top);
            if (height != wallpaper.getHeight() || top != wallpaper.getTop()) {
                sizeWallpaper(wallpaper, top, height);
                wallpaperResized = true; appliedHeight = height; appliedTop = top;
            }
        }

        void unclip(ViewGroup group) {
            if (group.getClipChildren()) { if (!unclipped.contains(group)) unclipped.add(group); group.setClipChildren(false); }
            if (group.getClipToPadding()) { if (!padding.contains(group)) padding.add(group); group.setClipToPadding(false); }
        }

        void restore() {
            if (viewport != null) viewport.update(0,0);
            if (wallpaperResized && wallpaper != null && wallpaper.getHeight() == appliedHeight
                    && wallpaper.getTop() == appliedTop && wallpaper.getWidth() > 0)
                sizeWallpaper(wallpaper, wallpaperTop, wallpaperHeight);
            for (ViewGroup g : unclipped) g.setClipChildren(true);
            for (ViewGroup g : padding) g.setClipToPadding(true);
        }

        static void sizeWallpaper(View v, int top, int h) {
            int w=v.getWidth(), left=v.getLeft();
            v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
            v.layout(left,top,left+w,top+h);
        }
    }

    private static final class MenuSurface extends Drawable {
        final ViewGroup footer, content, messages, hostFooter;
        final boolean compact;
        final int buttonWidth;
        final Drawable original;
        final ViewGroup.LayoutParams footerParams;
        final int originalHeight, appliedHeight;
        final int[] padding = new int[4], appliedPadding = new int[4];
        final IdentityHashMap<View, Drawable> changed = new IdentityHashMap<>();
        final IdentityHashMap<View,Drawable> applied = new IdentityHashMap<>();
        final IdentityHashMap<View,Drawable> foregrounds = new IdentityHashMap<>();
        final IdentityHashMap<View,Float> alphas = new IdentityHashMap<>();
        View toggleWidthTarget;
        ViewGroup.LayoutParams toggleWidthParams;
        int toggleOriginalWidth, toggleAppliedWidth;
        final IdentityHashMap<View, Margins> margins = new IdentityHashMap<>();
        final KyantGlassRenderer renderer;
        final float dp;
        final int[] footerPos = new int[2], contentPos = new int[2];
        final ViewTreeObserver.OnScrollChangedListener scrolling = this::invalidateSelf;
        final GlassButtonInteraction[] fx = {new GlassButtonInteraction(),new GlassButtonInteraction(),new GlassButtonInteraction()};
        final RectF[] bases = {new RectF(),new RectF(),new RectF()};
        final RectF transformed = new RectF();
        final float[] light = new float[2];
        int activeSlot = -1;
        long lastFrame;
        RenderNode raw;
        boolean renderFailed;

        private record Margins(ViewGroup.MarginLayoutParams params, int left, int right, int appliedLeft, int appliedRight) {}

        MenuSurface(Page page) {
            footer = page.footer;
            content = page.content;
            messages = page.messages;
            hostFooter = page.hostFooter;
            compact = page.compact;
            dp = footer.getResources().getDisplayMetrics().density;
            buttonWidth = Math.max(Math.round(42 * dp), Math.min(Math.round(48 * dp),
                    footer.getHeight() - footer.getPaddingTop() - footer.getPaddingBottom()));
            renderer = new KyantGlassRenderer(dp);
            original = footer.getBackground();
            footerParams = footer.getLayoutParams();
            originalHeight = footerParams.height;
            // Keep the native measured button area and add real top/side/bottom clearance.
            int vertical = Math.round(5 * dp), bottom = Math.round(10 * dp), side = Math.round(12 * dp);
            appliedHeight = originalHeight > 0 && originalHeight <= 80 * dp
                    ? originalHeight + vertical + bottom : originalHeight;
            padding[0] = footer.getPaddingLeft(); padding[1] = footer.getPaddingTop();
            padding[2] = footer.getPaddingRight(); padding[3] = footer.getPaddingBottom();
            appliedPadding[0] = padding[0] + side; appliedPadding[1] = padding[1] + vertical;
            appliedPadding[2] = padding[2] + side; appliedPadding[3] = padding[3] + bottom;
            footer.setBackground(this);
            footer.setPadding(appliedPadding[0], appliedPadding[1], appliedPadding[2], appliedPadding[3]);
            if (appliedHeight != originalHeight) {
                footerParams.height = appliedHeight;
                footer.setLayoutParams(footerParams);
            }
            if (Build.VERSION.SDK_INT >= 31) raw = new RenderNode("wx service menu strip");
            content.getViewTreeObserver().addOnScrollChangedListener(scrolling);
            ACTIVE.put(footer, new WeakReference<>(this));
        }

        private View control(int slot) {
            if (compact) return slot < 2 ? footer.getChildAt(slot) : null;
            return byId(footer, slot==0 ? "blq" : slot==1 ? "bll" : "blk");
        }

        void refresh() {
            View toggle=control(0), items=control(1), extra=control(2);
            restyle(toggle, true); restyle(items, true); restyle(extra, true);
            if (compact) {
                // Remove native regular-footer backing only on the exact compact input path.
                if (hostFooter != null && hostFooter != footer) {
                    restyle(hostFooter, true);
                    restyle(byId(hostFooter, "bfp"), true);
                    restyle(byId(hostFooter, "bl9"), true);
                    View panel=byId(hostFooter,"bkc");
                    if (panel == null || !panel.isShown() || panel.getHeight() == 0)
                        restyle(byId(hostFooter,"bl8"), true);
                }
                if (items instanceof ViewGroup field)
                    restyle(WeChatLayout.unique(field,"com.tencent.mm.ui.widget.cedit.api.MMFlexEditText"),true);
            } else if (items instanceof ViewGroup group) {
                // Keep real menu actions, drop the native rectangular pressed/selected overlay.
                for (int i=0;i<group.getChildCount();i++) {
                    View entry=group.getChildAt(i);
                    if (entry.getId()!=WeChatLayout.id(footer,"jgd")
                            || !(byId(entry,"bln") instanceof TextView)) continue;
                    restyle(entry,true);
                    restyle(byId(entry,"jh7"),true);
                    View divider=byId(entry,"d0v");
                    if (divider instanceof ImageView && !divider.isClickable() && divider.getWidth()<=3*dp) {
                        if (!alphas.containsKey(divider)) alphas.put(divider,divider.getAlpha());
                        divider.setAlpha(0f);
                    }
                }
                View icon=byId(footer,"blp");
                if (icon != null) restyle(icon,false);
            }
            if (toggle != null && toggle.getLayoutParams() != null) {
                ViewGroup.LayoutParams lp=toggle.getLayoutParams();
                if (toggleWidthParams!=lp || toggleWidthTarget!=toggle) {
                    toggleWidthParams=lp;toggleWidthTarget=toggle;toggleOriginalWidth=lp.width;
                }
                toggleAppliedWidth=buttonWidth;
                if (lp.width!=buttonWidth) {lp.width=buttonWidth;toggle.setLayoutParams(lp);}
            }
            applySpacing(toggle,0,items!=null&&items.isShown()?Math.round(6*dp):0);
            applySpacing(extra,items!=null&&items.isShown()?Math.round(6*dp):0,0);
            invalidateSelf();
        }

        private void applySpacing(View view, int left, int right) {
            if (view == null || !(view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams params)) return;
            Margins old = margins.get(view);
            if (old == null || old.params != params) old = new Margins(params, params.leftMargin, params.rightMargin, params.leftMargin, params.rightMargin);
            int l = old.left + left, r = old.right + right;
            if (params.leftMargin != l || params.rightMargin != r) {
                params.leftMargin = l; params.rightMargin = r; view.setLayoutParams(params);
            }
            margins.put(view, new Margins(params, old.left, old.right, l, r));
        }

        private void restyle(View view, boolean force) {
            if (view == null || view == footer) return;
            Drawable old = view.getBackground();
            if (!(applied.containsKey(view) && applied.get(view) == old) && (force || old instanceof ColorDrawable)) {
                changed.put(view, old);
                Drawable replacement = new ColorDrawable(Color.TRANSPARENT);
                applied.put(view, replacement);
                int l=view.getPaddingLeft(),t=view.getPaddingTop(),r=view.getPaddingRight(),b=view.getPaddingBottom();
                view.setBackground(replacement); view.setPadding(l,t,r,b);
            }
            Drawable fg=view.getForeground();
            if (fg != null && fg.isStateful() && !foregrounds.containsKey(view)) {
                foregrounds.put(view,fg); view.setForeground(null);
            }
        }

        private boolean geometry(int slot, RectF out) {
            View v=control(slot);
            if (v==null || v.getParent()!=footer || !v.isShown() || v.getWidth()<=0 || v.getHeight()<=0) {
                out.setEmpty();return false;
            }
            // Custom menu row: the circular switch and wide menu pill share a
            // single visible height, even though their native hit areas differ.
            float d=Math.min(v.getWidth(),v.getHeight())-2*dp;
            if(!compact) {
                float common=Float.MAX_VALUE;
                for(int i=0;i<3;i++) {
                    View c=control(i);
                    if(c==null||!c.isShown()||c.getWidth()<=0||c.getHeight()<=0)continue;
                    common=Math.min(common,i==1?c.getHeight()-2*dp:Math.min(c.getWidth(),c.getHeight())-2*dp);
                }
                if(common!=Float.MAX_VALUE)d=common;
            }
            if(d<=0)return false;
            float x=v.getX()+v.getWidth()*.5f,y=v.getY()+v.getHeight()*.5f;
            if(slot!=1)out.set(x-d*.5f,y-d*.5f,x+d*.5f,y+d*.5f);
            else if(!compact)out.set(v.getX()+dp,y-d*.5f,v.getX()+v.getWidth()-dp,y+d*.5f);
            else out.set(v.getX()+dp,v.getY(),v.getX()+v.getWidth()-dp,v.getY()+v.getHeight());
            return !out.isEmpty();
        }

        void touch(MotionEvent e) {
            if (e.getActionMasked()==MotionEvent.ACTION_DOWN) {
                activeSlot=-1;
                for(int i=0;i<3;i++) if(geometry(i,bases[i])&&bases[i].contains(e.getX(),e.getY())) {activeSlot=i;break;}
            }
            if(activeSlot<0)return;
            fx[activeSlot].onMotionEvent(e,bases[activeSlot],footer);
            if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL)activeSlot=-1;
            invalidateSelf();
        }

        @Override public void draw(Canvas canvas) {
            int w = footer.getWidth(), h = footer.getHeight();
            if (w <= 0 || h <= 0) return;
            boolean dark = WeChatLayout.night(footer);
            int pad = Math.round(28 * dp);
            RenderNode source = null;
            if (Build.VERSION.SDK_INT >= 31 && raw != null && !renderFailed && canvas.isHardwareAccelerated()) {
                raw.setPosition(0, 0, w+2*pad, h+2*pad);
                RecordingCanvas recording = raw.beginRecording(w+2*pad, h+2*pad);
                try {
                    // Neutral backing is offscreen only; actual gaps reveal the native chat surface.
                    recording.drawColor(dark ? 0xff111111 : 0xffededed);
                    footer.getLocationInWindow(footerPos);
                    content.getLocationInWindow(contentPos);
                    recording.translate(pad + contentPos[0]-footerPos[0], pad + contentPos[1]-footerPos[1]);
                    content.draw(recording);
                    source = raw;
                } catch (RuntimeException | LinkageError failure) {
                    renderFailed = true;
                } finally {
                    raw.endRecording();
                }
            }
            // Menu switch and menu group are separate floating glass surfaces; native
            // children are laid out inside each surface, so hit boxes and ink stay aligned.
            long now=System.nanoTime();float dt=lastFrame==0?.016f:Math.min(.05f,(now-lastFrame)*1e-9f);
            lastFrame=now;boolean anim=false;
            for(int i=0;i<3;i++) {
                anim|=fx[i].step(dt);
                if(!geometry(i,bases[i]))continue;
                fx[i].computeTransform(bases[i],dp,transformed,null,light);
                int kind = i == 1 ? KyantGlassRenderer.BAR : KyantGlassRenderer.BUTTON;
                renderer.drawServiceControl(canvas, i, kind, source, pad, transformed, dark, light, fx[i].glowAmount());
            }
            if(anim && footer.isShown())footer.postInvalidateOnAnimation();else lastFrame=0;
        }

        void restore() {
            if (content.getViewTreeObserver().isAlive()) content.getViewTreeObserver().removeOnScrollChangedListener(scrolling);
            ACTIVE.remove(footer);
            for (GlassButtonInteraction interaction:fx) interaction.reset();
            if(toggleWidthTarget!=null&&toggleWidthTarget.getLayoutParams()==toggleWidthParams&&toggleWidthParams.width==toggleAppliedWidth) {
                toggleWidthParams.width=toggleOriginalWidth;toggleWidthTarget.setLayoutParams(toggleWidthParams);
            }
            for(Map.Entry<View,Float> e:alphas.entrySet())if(e.getKey().getAlpha()==0)e.getKey().setAlpha(e.getValue());
            alphas.clear();
            for(Map.Entry<View,Drawable> e:foregrounds.entrySet())if(e.getKey().getForeground()==null)e.getKey().setForeground(e.getValue());
            foregrounds.clear();
            for (Map.Entry<View,Margins> entry : margins.entrySet()) {
                View v = entry.getKey(); Margins m = entry.getValue();
                if (v.getLayoutParams() == m.params && m.params.leftMargin == m.appliedLeft && m.params.rightMargin == m.appliedRight) {
                    m.params.leftMargin = m.left; m.params.rightMargin = m.right; v.setLayoutParams(m.params);
                }
            }
            for (Map.Entry<View,Drawable> entry : changed.entrySet()) {
                View v = entry.getKey();
                if (v.getBackground() != applied.get(v)) continue;
                int l=v.getPaddingLeft(), t=v.getPaddingTop(), r=v.getPaddingRight(), b=v.getPaddingBottom();
                v.setBackground(entry.getValue()); v.setPadding(l,t,r,b);
            }
            changed.clear(); applied.clear();
            boolean ownedPadding = footer.getPaddingLeft() == appliedPadding[0] && footer.getPaddingTop() == appliedPadding[1]
                    && footer.getPaddingRight() == appliedPadding[2] && footer.getPaddingBottom() == appliedPadding[3];
            if (footer.getBackground() == this) footer.setBackground(original);
            if (ownedPadding) footer.setPadding(padding[0], padding[1], padding[2], padding[3]);
            if (footer.getLayoutParams() == footerParams && footerParams.height == appliedHeight && appliedHeight != originalHeight) {
                footerParams.height = originalHeight; footer.setLayoutParams(footerParams);
            }
        }
        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
