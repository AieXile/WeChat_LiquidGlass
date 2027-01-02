package io.github.liuran001.mmliquidglass;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Comparator;

// Observe the native RelativeLayout's dispatch. It still owns focus, click and long press.
final class WeChatHeader extends Drawable implements View.OnAttachStateChangeListener,
        ViewTreeObserver.OnPreDrawListener, Runnable {
    private static final int TAG = 0x7f5a000a;
    private final ViewGroup bar;
    private final View actions;
    private final View up;
    private final View arrow, unread;
    private final Drawable original;
    private final int left, right, visibility;
    private final float dp;
    private final Button[] keys;
    private final ArrayList<ViewGroup> clipped = new ArrayList<>();
    private View toolbarContainer;
    private float oldZ;
    private android.view.ViewOutlineProvider oldOutline;

    private final ScrollEdge edge;
    private final ChatTitleCapsule capsule;
    private final int titleId, nameId;
    private final KyantGlassRenderer renderer;
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rightLimit = new RectF();
    private Button pressed;
    private long lastFrame;
    private boolean scheduled, restored, hidden;
    private final boolean serviceMode;
    private final Action[] pairedActions;
    private record Action(View target, ImageView icon) {}

    static void home(View root) {
        View bar = root.findViewById(WeChatLayout.id(root, "hb"));
        if (!(bar instanceof RelativeLayout) || bar.getTag(TAG) != null) return;
        View actions = bar.findViewById(WeChatLayout.id(bar, "coy"));
        if (!(actions instanceof ViewGroup) || ((ViewGroup) actions).getChildCount() != 2) return;
        View search = actions.findViewById(WeChatLayout.id(bar, "jha"));
        View add = actions.findViewById(WeChatLayout.id(bar, "jga"));
        if (search == null || add == null || !search.isClickable() || !add.isClickable()) return;
        new WeChatHeader((ViewGroup) bar, actions, null, null, search, add, null, null, null, false);
    }

    static WeChatHeader chat(View root, View wallpaper, ViewGroup list) {
        return chat(root, wallpaper, list, false);
    }

    static WeChatHeader service(View root, View wallpaper, ViewGroup list) {
        return chat(root, wallpaper, list, true);
    }

    private static WeChatHeader chat(View root, View wallpaper, ViewGroup list, boolean service) {
        if (root == null || !root.getClass().getName().equals("com.tencent.mm.pluginsdk.ui.chat.ChattingUILayout")) return null;
        View bar = root.findViewById(WeChatLayout.id(root, "cob"));
        // Search opens a standalone ChattingUI. Its toolbar is a sibling of the
        // content, so only consider the action bar of the nearest AppCompat host.
        if (bar == null) {
            for (View v = root; v.getParent() instanceof ViewGroup;) {
                ViewGroup host = (ViewGroup) v.getParent();
                if (host.getClass().getName().equals("androidx.appcompat.widget.ActionBarOverlayLayout")) {
                    View container = WeChatLayout.unique(host, "androidx.appcompat.widget.ActionBarContainer");
                    if (container != null && container.getParent() == host && container.isShown()) {
                        bar = container.findViewById(WeChatLayout.id(root, "cob"));
                    }
                    break;
                }
                v = host;
            }
        }
        if (!(bar instanceof RelativeLayout) || bar.getLayoutDirection() != View.LAYOUT_DIRECTION_LTR
                || bar.getTag(TAG) != null || !bar.isShown()) return null;
        View up = bar.findViewById(WeChatLayout.id(bar, "actionbar_up_indicator"));
        View more = bar.findViewById(WeChatLayout.id(bar, "fq"));
        View actions = bar.findViewById(WeChatLayout.id(bar, "coz"));
        if (up == null || !(up.getParent() instanceof View parent)
                || (!up.isClickable() && !(service && parent.isClickable())) || !up.isShown()) return null;
        View back = up.findViewById(WeChatLayout.id(bar, "a4p"));
        if (!(back instanceof ImageView)) return null;
        boolean normalAction = more instanceof ImageView && more.isClickable() && more.isShown()
                && actions != null && actions.findViewById(more.getId()) == more;
        Action[] nativeActions = serviceActions((ViewGroup)bar);
        boolean multi = service || nativeActions.length > 1 || (!normalAction && nativeActions.length > 0);
        if (!normalAction && !multi) return null;
        if (multi) {
            View title = bar.findViewById(WeChatLayout.id(bar, "obn"));
            if (!(title instanceof TextView) || !title.isShown()) return null;
        }
        return new WeChatHeader((ViewGroup)bar, actions, up, back, parent,
                normalAction ? actions : null, wallpaper, list, multi ? nativeActions : null, service);
    }

    // Keep both native click targets even when two icons share a glass surface.
    private static Action[] serviceActions(ViewGroup bar) {
        View actions=bar.findViewById(WeChatLayout.id(bar,"coz"));
        if (!(actions instanceof ViewGroup) || !actions.isShown()) return new Action[0];
        ArrayList<ImageView> icons=new ArrayList<>();
        collectIcons(actions,bar,icons);
        ArrayList<Action> result=new ArrayList<>();
        for (ImageView icon:icons) {
            View target=icon;
            for (View v=icon; ; ) {
                if (v.isClickable() && compactAction(v,bar) && iconCount(v,icons)==1) {
                    target=v;break;
                }
                if (v==actions || !(v.getParent() instanceof View next))break;
                v=next;
            }
            // A toolbar may dispatch actions through its item container without
            // marking the icon itself clickable. Keep the native hit area as-is.
            boolean duplicate=false;
            for(Action old:result)if(old.target==target){duplicate=true;break;}
            if(!duplicate)result.add(new Action(target,icon));
        }
        result.sort(Comparator.comparingDouble(a->nativeX(a.icon,bar)));
        // One left button plus at most five actual right actions; slot 6 is title.
        if(result.size()>5)return new Action[0];
        return result.toArray(new Action[0]);
    }

    private static boolean compactAction(View v, ViewGroup bar) {
        float dp=bar.getResources().getDisplayMetrics().density;
        return v.isShown()&&v.getWidth()>0&&v.getWidth()<=96*dp
                &&v.getHeight()>0&&v.getHeight()<=bar.getHeight()+8*dp;
    }

    private static void collectIcons(View v, ViewGroup bar, ArrayList<ImageView> result) {
        if(!v.isShown()||v.getAlpha()<=0||v.getWidth()<=0||v.getHeight()<=0||result.size()>5)return;
        float dp=bar.getResources().getDisplayMetrics().density;
        if(v instanceof ImageView icon) {
            if(icon.getWidth()>=12*dp&&icon.getHeight()>=12*dp
                    &&icon.getWidth()<=64*dp&&icon.getHeight()<=64*dp
                    &&(icon.getDrawable()!=null||icon.getId()==WeChatLayout.id(bar,"fq")))result.add(icon);
        } else if(v instanceof ViewGroup group) {
            for(int i=0;i<group.getChildCount();i++)collectIcons(group.getChildAt(i),bar,result);
        }
    }

    private static int iconCount(View v, ArrayList<ImageView> icons) {
        int count=0;
        for(ImageView icon:icons)for(View child=icon;;) {
            if(child==v){count++;break;}
            if(!(child.getParent() instanceof View next))break;
            child=next;
        }
        return count;
    }

    private static float nativeX(View v, ViewGroup bar) {
        float x=v.getWidth()*.5f;
        for(View c=v;c!=bar&&c.getParent() instanceof View parent;c=parent)
            x+=c.getLeft()-parent.getScrollX();
        return x;
    }

    private WeChatHeader(ViewGroup bar, View actions, View up, View arrow, View first, View second,
                         View wallpaper, ViewGroup list, Action[] serviceActions, boolean service) {
        this.bar = bar;
        this.serviceMode = serviceActions != null;
        pairedActions = service && serviceActions.length == 2 ? serviceActions : null;
        this.actions = actions;
        this.up = up;
        this.arrow = arrow;
        View badge = up == null ? null : up.findViewById(WeChatLayout.id(bar, "osp"));
        unread = badge instanceof TextView && badge.getParent() == up && arrow.getParent() == up ? badge : null;
        dp = bar.getResources().getDisplayMetrics().density;
        original = bar.getBackground();
        visibility = actions == null ? View.GONE : actions.getVisibility();

        left = up == null ? 0 : up.getPaddingLeft();
        right = up == null ? 0 : up.getPaddingRight();
        if (up != null) {
            // Shift the chevron's ink left without changing the measured button width.
            int inset = Math.round(1.2f * dp);
            up.setPadding(left + inset, up.getPaddingTop(),
                    right + Math.round(14 * dp) - inset, up.getPaddingBottom());
        }
        if (pairedActions != null) {
            // Animate the existing container as one lens. WeChat continues to
            // dispatch search and settings separately to its own children.
            keys = new Button[]{new Button(first, 14), new Button(actions, 0)};
        } else if (serviceMode) {
            keys=new Button[1+serviceActions.length];
            keys[0]=new Button(first,14);
            for(int i=0;i<serviceActions.length;i++) {
                Action a=serviceActions[i];
                keys[i+1]=new Button(a.target,0,a.icon);
            }
        } else keys=second==null ? new Button[]{new Button(first,14)}
                : new Button[]{new Button(first,up==null?0:14),new Button(second,up==null?0:-10)};
        edge = up != null && Build.VERSION.SDK_INT >= 31 ? new ScrollEdge(bar, wallpaper, list, dp) : null;
        renderer = up != null ? new KyantGlassRenderer(dp) : null;
        capsule = up != null ? new ChatTitleCapsule() : null;
        titleId = up != null ? WeChatLayout.id(bar, "gp") : 0;
        nameId = up != null ? WeChatLayout.id(bar, "obn") : 0;
        for (Button key : keys) {
            for (View v = key.target; v.getParent() instanceof ViewGroup;) {
                ViewGroup parent = (ViewGroup) v.getParent();
                if (parent.getClipChildren()) {
                    clipped.add(parent);
                    parent.setClipChildren(false);
                }
                if (parent.getClass().getName().endsWith(".ActionBarContainer")) {
                    if (toolbarContainer == null) {
                        toolbarContainer = parent;
                        oldZ = parent.getTranslationZ();
                        oldOutline = parent.getOutlineProvider();
                        parent.setOutlineProvider(null);
                        parent.setTranslationZ(oldZ + .01f);
                        if (parent.getParent() instanceof ViewGroup) {
                            ViewGroup root = (ViewGroup) parent.getParent();
                            if (root.getClipChildren()) {
                                clipped.add(root);
                                root.setClipChildren(false);
                            }
                        }
                    }
                    break;
                }
                if (parent.getHeight() > bar.getHeight()*2) break;
                v = parent;
            }
        }
        bar.setTag(TAG, this);
        bar.setBackground(this);
        bar.addOnAttachStateChangeListener(this);
        bar.getViewTreeObserver().addOnPreDrawListener(this);
        onPreDraw();
    }

    private final class Button {
        final View target;
        final ImageView icon;
        final GlassButtonInteraction fx = new GlassButtonInteraction();
        final RectF base = new RectF(), glass = new RectF();
        final float[] transform = new float[4], lit = new float[2];
        final float x, y;
        float dx;
        final float originalScaleX, originalScaleY;
        final float[] center=new float[2];
        final RectF ink=new RectF();
        Button(View v,float shift){this(v,shift,null);}
        Button(View v, float shift, ImageView glyph) {
            target = v;
            icon=glyph;
            originalScaleX=v.getScaleX();originalScaleY=v.getScaleY();
            x = v.getTranslationX();
            y = v.getTranslationY();
            dx = shift * dp;
            target.setTranslationX(x + dx);
        }

        void iconCenter(ImageView icon) {
            // Use the drawable's actual image-matrix bounds, including padding.
            // Ignore our own target transform, otherwise repeated drawing drifts.
            Drawable d=icon.getDrawable();
            if(d!=null&&!d.getBounds().isEmpty()) {
                ink.set(d.getBounds());icon.getImageMatrix().mapRect(ink);
                center[0]=ink.centerX()+icon.getPaddingLeft();
                center[1]=ink.centerY()+icon.getPaddingTop();
            } else {
                center[0]=(icon.getWidth()+icon.getPaddingLeft()-icon.getPaddingRight())*.5f;
                center[1]=(icon.getHeight()+icon.getPaddingTop()-icon.getPaddingBottom())*.5f;
            }
            for(View v=icon;v!=target&&v.getParent() instanceof View parent;v=parent) {
                center[0]+=v.getX()-parent.getScrollX();
                center[1]+=v.getY()-parent.getScrollY();
            }
            center[0]+=target.getLeft()+x;center[1]+=target.getTop()+y;
            for(View v=(View)target.getParent();v!=bar&&v.getParent() instanceof View parent;v=parent) {
                center[0]+=v.getX()-parent.getScrollX();center[1]+=v.getY()-parent.getScrollY();
            }
        }

        void layoutPair(RectF back) {
            iconCenter(pairedActions[0].icon);
            float first = center[0];
            iconCenter(pairedActions[1].icon);
            float last = center[0];
            float width = ChatHeaderGeometry.pairWidth(first, last, back.height());
            float end = bar.getWidth() - Math.max(0f, back.left);
            dx = end - width * .5f - (first + last) * .5f;
            if (base.left != end - width || base.right != end
                    || base.top != back.top || base.bottom != back.bottom) invalidateSelf();
            base.set(end - width, back.top, end, back.bottom);
            update();
        }

        void layout(float serviceRadius) {
            if(icon!=null) {
                float h=serviceRadius;
                if(base.left!=center[0]-h||base.top!=center[1]-h||base.right!=center[0]+h||base.bottom!=center[1]+h)
                    invalidateSelf();
                base.set(center[0]-h,center[1]-h,center[0]+h,center[1]+h);
                update();return;
            }
            float cx = target.getLeft() + x + dx + target.getWidth() * .5f;
            for (View v = (View) target.getParent(); v != bar && v.getParent() instanceof View;
                 v = (View) v.getParent()) cx += v.getX();
            // Native home icons have asymmetric padding toward the middle of the pair.
            if (up == null) cx += (target.getLeft() == 0 ? 4 : -4) * dp;
            float cy = bar.getHeight() * .5f;
            float h = Math.min(cy - dp, 21.5f * dp);
            // Match the available height even on compact chat toolbars.
            float w = up == null ? 20 * dp : h;
            if (unread != null && target == keys[0].target && arrow.getWidth() > 0) {
                // Anchor the left cap to the arrow alone. The native badge also
                // carries a trailing margin which is not part of its visible ink.
                cx += up.getX() + (arrow.getRight() + up.getPaddingRight() - target.getWidth()) * .5f;
                if (unread.getVisibility() == View.VISIBLE && unread.getWidth() > 0) {
                    float extra = ChatHeaderGeometry.extension(h, arrow.getRight(), up.getPaddingRight(),
                            unread.getRight(), dp);
                    cx += extra * .5f;
                    w += extra * .5f;
                }
            }
            if (base.left != cx-w || base.top != cy-h || base.right != cx+w || base.bottom != cy+h) {
                invalidateSelf();
            }
            base.set(cx-w,cy-h,cx+w,cy+h);
            update();
        }

        void update() {
            fx.computeTransform(base, dp, glass, transform, lit);
            target.setTranslationX(x + dx + transform[0]);
            target.setTranslationY(y + transform[1]);
            target.setScaleX(originalScaleX*transform[2]);
            target.setScaleY(originalScaleY*transform[3]);
        }

        void reset() {
            fx.reset();
            target.setTranslationX(x);
            target.setTranslationY(y);
            target.setScaleX(originalScaleX);
            target.setScaleY(originalScaleY);
        }
    }

    static void touch(View view, MotionEvent event) {
        Object tag = view.getTag(TAG);
        if (!(tag instanceof WeChatHeader)) return;
        WeChatHeader header = (WeChatHeader) tag;
        if (header.hidden) return;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            header.pressed = null;
            for (Button key : header.keys) {
                if (key.base.contains(event.getX(), event.getY())) header.pressed = key;
            }
        }
        Button key = header.pressed;
        if (key == null) return;
        key.fx.onMotionEvent(event, key.base, view);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) header.pressed = null;
        header.schedule();
    }

    private void schedule() {
        if (scheduled || restored) return;
        scheduled = true;
        bar.postOnAnimation(this);
    }

    @Override public void run() {
        scheduled = false;
        if (restored) return;
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? .016f : Math.min(.05f, (now-lastFrame)*1e-9f);
        lastFrame = now;
        boolean active = false;
        for (Button key : keys) {
            active |= key.fx.step(dt);
            key.update();
        }
        invalidateSelf();
        if (active && bar.isShown() && bar.hasWindowFocus()) {
            schedule();
            return;
        }
        lastFrame = 0;
        if (active) {
            pressed = null;
            for (Button key : keys) {
                key.fx.reset();
                key.update();
            }
        }
    }

    @Override public boolean onPreDraw() {
        if (restored) return true;
        if (serviceMode && !attached()) {
            bar.requestLayout();
            return true;
        }
        if (up == null) {
            int page = LiquidGlassInstaller.selectedWeChatPage();
            if (page >= 0) hidden = page != 0;
            if (hidden && actions.getVisibility() == View.VISIBLE) actions.setVisibility(View.INVISIBLE);
            if (!hidden && actions.getVisibility() == View.INVISIBLE) actions.setVisibility(visibility);
            if (hidden) return true;
        }
        float radius=21.5f*dp;
        if(serviceMode && pairedActions == null) {
            for(int i=1;i<keys.length;i++)keys[i].iconCenter(keys[i].icon);
            for(int i=1;i<keys.length;i++) {
                Button key=keys[i];
                float prev=i>1?keys[i-1].center[0]:Float.NaN;
                float next=i+1<keys.length?keys[i+1].center[0]:Float.NaN;
                radius=Math.min(radius,ChatHeaderGeometry.actionRadius(bar.getWidth(),bar.getHeight(),
                        key.center[0],key.center[1],prev,next,dp));
            }
        }
        keys[0].layout(radius);
        if (pairedActions != null) keys[1].layoutPair(keys[0].base);
        else for (int i = 1; i < keys.length; i++) keys[i].layout(radius);
        if (capsule != null && (GlassConfig.titleCapsule || !capsule.bounds.isEmpty())) {
            capsule.begin();
            if (GlassConfig.titleCapsule && titleId != 0 && nameId != 0) {
                View title = bar.findViewById(titleId);
                if (title != null && title.getParent() == bar
                        && title.findViewById(nameId) instanceof TextView name
                        && name.isShown() && name.length() > 0) capsule.include(title);
            }
            RectF rightBound;
            if (keys.length > 1) rightBound = keys[1].base;
            else {
                float x = bar.getWidth();
                if (actions != null && actions.isShown() && actions.getWidth() > 0) {
                    int[] actionPos = new int[2], barPos = new int[2];
                    actions.getLocationInWindow(actionPos);
                    bar.getLocationInWindow(barPos);
                    x = Math.min(x, actionPos[0] - barPos[0]);
                }
                rightLimit.set(x, 0, x + dp, bar.getHeight());
                rightBound = rightLimit;
            }
            if (capsule.finish(keys[0].base, rightBound, bar.getHeight(), dp)) invalidateSelf();
        }

        if (edge != null && edge.changed()) invalidateSelf();
        return true;
    }

    @Override public void draw(Canvas c) {
        if (up == null) {
            if (original != null) {
                original.setBounds(getBounds());
                original.draw(c);
            }
            if (hidden) return;
            for (Button key : keys) {
                float strength = key.fx.glowAmount();
                if (strength <= .001f) continue;
                glow.setColor(WeChatLayout.night(bar) ? 0x36ffffff : 0x19000000);
                glow.setAlpha(Math.round(glow.getAlpha()*strength));
                c.drawOval(key.glass, glow);
                glow.setShader(new RadialGradient(key.lit[0], key.lit[1], 32*dp,
                        0xaaffffff,0x00ffffff,Shader.TileMode.CLAMP));
                glow.setAlpha(Math.round(190 * strength));
                c.drawOval(key.glass, glow);
                glow.setShader(null);
            }
            return;
        }

        boolean dark = WeChatLayout.night(bar);
        RenderNode source = null;
        int pad = 0;
        if (edge != null && c.isHardwareAccelerated()) {
            source = edge.draw(c, dark);
            pad = edge.pad;
        }
        capsule.draw(renderer, c, source, pad, dark);
        for (int i = 0; i < keys.length; i++) {
            Button key = keys[i];
            if (key.target.isShown()) renderer.draw(c, i, KyantGlassRenderer.HEADER_BUTTON, source, pad,
                    key.glass, key.glass.height()/2, dark, 0f, key.lit, key.fx.glowAmount());
        }
    }

    int aboveContent(View content) {
        if (up == null || !bar.isShown() || !content.isShown()) return 0;
        int[] barPos = new int[2], contentPos = new int[2];
        bar.getLocationInWindow(barPos); content.getLocationInWindow(contentPos);
        int status = Math.min(Math.max(0, barPos[1]), Math.round(58 * dp));
        int top = Math.max(0, barPos[1] - status);
        return Math.min(Math.max(0, contentPos[1] - top), bar.getHeight() + status + Math.round(20 * dp));
    }

    boolean attached() {
        if (restored || !bar.isAttachedToWindow() || !bar.isShown()) return false;
        for (Button key : keys) if (!key.target.isAttachedToWindow()) return false;
        // Service actions may be inflated after the title/left button; rebind
        // without having to force users to leave and re-enter the conversation.
        if(up!=null) {
            Action[] current=serviceActions(bar);
            if (pairedActions != null) {
                if (current.length != pairedActions.length || actions != bar.findViewById(actions.getId())) return false;
                for (int i = 0; i < current.length; i++)
                    if (!current[i].equals(pairedActions[i])) return false;
            } else if(serviceMode) {
                if(current.length!=keys.length-1)return false;
                for(int i=0;i<current.length;i++)
                    if(current[i].target!=keys[i+1].target||current[i].icon!=keys[i+1].icon)return false;
            } else if(current.length>1)return false;
        }
        return true;
    }

    void restore() {
        if (restored) return;
        restored = true;
        bar.removeCallbacks(this);
        bar.removeOnAttachStateChangeListener(this);
        if (bar.getViewTreeObserver().isAlive()) bar.getViewTreeObserver().removeOnPreDrawListener(this);
        bar.setTag(TAG, null);
        if (bar.getBackground() == this) bar.setBackground(original);
        for (Button key : keys) key.reset();
        if (edge != null) edge.detach();
        if (toolbarContainer != null) {
            toolbarContainer.setTranslationZ(oldZ);
            toolbarContainer.setOutlineProvider(oldOutline);
        }
        for (ViewGroup group : clipped) group.setClipChildren(true);
        if (up != null) up.setPadding(left, up.getPaddingTop(), right, up.getPaddingBottom());
        else if (hidden) actions.setVisibility(visibility);
    }

    @Override public void onViewAttachedToWindow(View v) {}
    @Override public void onViewDetachedFromWindow(View v) { restore(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
}
